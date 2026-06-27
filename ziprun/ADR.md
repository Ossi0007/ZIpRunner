# Architecture Decision Records (ADR) — ZipRun Reassignment Engine

## ADR-1: Where does routing logic live?

**Context**
ZipRun requires a pluggable routing engine capable of recommending optimal delivery agents for orders when disruptions occur. We needed to establish a clear architectural boundary for where domain routing rules reside within the Spring Boot backend, ensuring that routing logic does not leak into web controllers, transaction management, or event publishing workflows.

**Options considered**
(a) **Rich Domain Model (Entity Methods)** — Placing routing algorithms directly on the `Order` or `Agent` JPA entities; adheres to pure DDD but couples data models to external services like the LLM gateway.  
(b) **Application Service Layer** — Embedding routing logic directly inside `OrderService` or `ReassignmentService`; simple to wire but risks growing into a bloated service class that mixes business workflow, persistence, event publishing, and algorithmic selection.  
(c) **Dedicated Strategy Pattern Layer** — Decoupling routing rules into independent strategy components (`com.ziprun.service.strategy`) governed by a central `RoutingEngine` facade that orchestrates data retrieval and execution.

**Decision**
Chose option (c) — Dedicated Strategy Pattern Layer. All routing logic is strictly isolated within implementations of the `RoutingStrategy` interface (`RuleBasedRoutingStrategy` and `AIRoutingStrategy`). The `RoutingEngine` acts as a unified facade that injects the active strategy, fetches available agents, executes the recommendation, and handles persistence. This enforces a strict boundary: `OrderService` manages HTTP workflows, `AgentService` handles status transitions, and the strategy layer focuses exclusively on algorithmic and AI matching.

**Tradeoffs accepted**
Adopting a dedicated strategy layer introduces structural boilerplate, requiring separate interfaces, strategy implementations, and an engine facade rather than procedural inline code. Furthermore, the `RoutingEngine` assumes the responsibility of pre-fetching the available agent roster before invoking the strategy, which slightly increases in-memory data hydration overhead to keep repository dependencies out of the individual strategy implementations.

---

## ADR-2: How does runtime strategy switching work?

**Context**
The routing engine supports both a rule-based strategy and an AI strategy, and the active strategy must be switchable at runtime without a JVM restart or code deployment. The routing contract is called from two distinct paths: an HTTP endpoint for on-demand suggestions (`POST /api/orders/{id}/suggest`) and an async event handler in the agentic re-planning loop (`AgenticReplanListener`). Sprint 2 will introduce a third strategy (`ZoneAffinityStrategy`), requiring a wiring mechanism that accommodates new strategies without modifying existing selection logic.

**Options considered**
(a) **Spring `@Qualifier` with property reload** — Simple but requires a context refresh or JVM restart to switch, failing the runtime switchability requirement.  
(b) **Database Configuration Table** — Storing the active strategy flag in an `app_settings` table; allows instant switching but incurs unnecessary database query overhead on every single routing execution.  
(c) **Auto-wired Strategy Map with Dynamic Configuration Bean** — Injecting a `List<RoutingStrategy>` into `RoutingEngine` mapped by `getStrategyName()`, paired with a thread-safe `RoutingConfig` bean (backed by an `AtomicReference`) that is toggleable via a dedicated REST endpoint (`PUT /api/config/strategy`).

**Decision**
Chose option (c) — Auto-wired Strategy Map with Dynamic Configuration Bean. Spring automatically injects all `RoutingStrategy` implementations into the `RoutingEngine`, where they are mapped in memory by their explicit identifier (`RULE_BASED`, `AI`). The `RoutingConfig` bean holds the active strategy state, initialized from `application.properties` but instantly toggleable via `ConfigController`. Because `RoutingEngine` is injected into both `OrderService` (HTTP path) and `AgenticReplanListener` (async path), both callers seamlessly execute the same dynamically active strategy. Adding `ZoneAffinityStrategy` in Sprint 2 requires only implementing the `RoutingStrategy` interface and annotating the class with `@Component`—zero changes to the engine or selection logic.

**Tradeoffs accepted**
Because the active strategy is stored in an in-memory `AtomicReference`, the runtime toggle state is ephemeral; if the JVM restarts, it reverts to the default property in `application.properties`. For a single-instance operational tool, this avoids the heavy infrastructure of a shared cache or database table, but in a multi-instance production environment, it would require backing by Redis or a distributed pub/sub mechanism.

---

## ADR-3: How does the system stay healthy when the LLM is unavailable?

**Context**
The `AIRoutingStrategy` relies on an external LLM Gateway (Gemini, Groq, or Ollama) to compute reassignment recommendations and generate plain-English reasoning. External LLMs introduce multiple distinct failure modes—network timeouts, quota exhaustion/rate limits, malformed JSON responses, and hallucinated agent IDs. We must establish a robust handling mechanism to ensure system reliability, particularly in the async re-plan path where an AI failure must not result in a silently dropped recommendation.

**Options considered**
(a) **Fail Hard (Throw Exception)** — Aborting the transaction and returning an HTTP 500 or leaving the order stranded; unacceptable as it leaves operations managers without actionable guidance.  
(b) **Synchronous Retries with Exponential Backoff** — Blocking the thread to retry the LLM call; unviable for emergency re-planning because it delays recovery and risks exhausting thread pools during major fleet disruptions.  
(c) **Graceful Degradation (Automated Fallback to Rule-Based Strategy)** — Wrapping the LLM invocation, JSON parsing, and agent ID validation in a robust try-catch block that logs the specific failure and immediately delegates to `RuleBasedRoutingStrategy`.

**Decision**
Chose option (c) — Graceful Degradation to Rule-Based Strategy. Inside `AIRoutingStrategy`, the raw gateway call, markdown stripping, Jackson JSON parsing, and roster matching are heavily guarded. If the LLM times out, returns malformed JSON, or recommends an unknown agent ID, the strategy logs an explicit warning (`logger.warn`) and immediately calls `ruleBasedRoutingStrategy.generateSuggestion`. To maintain complete operational transparency, the strategy appends a notice to the suggestion's reasoning indicating that an automated fallback occurred due to AI unavailability, and adjusts the confidence score accordingly.

**Tradeoffs accepted**
Automated fallback masks external LLM failures from the end user; operations managers receive a valid recommendation without a hard error prompt, meaning they must read the reasoning text or inspect application logs to realize the AI gateway degraded. Additionally, the fallback recommendation relies on deterministic logic (lowest active order count) rather than multi-variable AI analysis, accepting a less sophisticated match in exchange for guaranteed operational continuity.

---

## ADR-4: How is the agentic loop triggered and kept off the request path?

**Context**
When an agent goes offline (`PATCH /api/agents/{id}/status`), the system must automatically identify affected orders, execute the active routing strategy, and queue reassignment suggestions. The PATCH endpoint must return immediately to keep the request path highly performant, requiring a mechanism to decouple the re-planning loop from the synchronous web thread while ensuring reliability.

**Options considered**
(a) **Scheduled Database Poller** — A `@Scheduled` cron job that periodically scans the database for orders assigned to offline agents; introduces latency and incurs redundant polling queries.  
(b) **External Message Broker** — Publishing events to RabbitMQ or Kafka; provides robust durability but introduces heavy external infrastructure overhead that is architectural overkill for Sprint 1.  
(c) **Spring Domain Events (`ApplicationEventPublisher` + `@Async`)** — Publishing an in-memory `AgentOfflineEvent` that is processed asynchronously by an `@EventListener` running on a dedicated thread pool.

**Decision**
Chose option (c) — Spring Domain Events with `@Async`. When `AgentService` updates an agent's status to `OFFLINE`, it executes `eventPublisher.publishEvent(new AgentOfflineEvent(id))` and immediately returns the HTTP response. The `AgenticReplanListener` intercepts the event in a dedicated asynchronous task executor pool (`@EnableAsync`). The listener fetches stranded orders, checks for existing pending suggestions to avoid generating duplicates if an agent toggles offline twice, and wraps the `RoutingEngine` call in a dedicated try-catch block so that an unhandled failure in one order's re-plan does not halt the processing of other stranded orders.

**Tradeoffs accepted**
Using Spring's in-memory event publisher means event delivery is bound to the active JVM lifecycle; if the application crashes immediately after the PATCH commits but before the async thread pool processes the event, the re-planning trigger is lost. This is an acceptable simplicity tradeoff for Sprint 1, with the explicit roadmap plan to upgrade to a transactional outbox pattern or persistent queue in Sprint 3 when strict SLA hardening is introduced.

---

## ADR-5: What did you design to extend, and what did you deliberately leave for later?

**Context**
Architectural design requires balancing immediate sprint execution against future roadmap requirements. Sprint 2 and 3 will introduce complex constraints—zone awareness (`ZoneAffinityStrategy`), weight classes, vehicle capacities, and SLA countdown dashboards. We must define explicit extension seams in the current codebase to support these additions without structural rewiring, while establishing strict boundary priorities for what was deliberately excluded from Sprint 1.

**Options considered**
(a) **Strict YAGNI (You Aren't Gonna Need It)** — Building only the exact fields and methods required for today's assignment loop; avoids premature abstraction but guarantees painful, high-risk database migrations in Sprint 2.  
(b) **Full Foundation Seams + Deliberate Scoping** — Adding lightweight architectural seams (entity placeholder fields and an open strategy contract) while consciously excluding non-essential workflow enhancements to focus entirely on the correctness of the reactive re-planning loop.

**Decision**
Chose option (b) — Full Foundation Seams + Deliberate Scoping.  
* **Design for Extension (The Seam)**: We built explicit seams directly into the domain entities (`Order.java` and `Agent.java`) by including clean, nullable placeholder fields (`zone`, `weightClass`, `slaDeadline`, `maxCapacity`). These incur zero runtime cost today but eliminate the need for complex schema migrations during Sprint 2. Furthermore, our `RoutingStrategy` contract is an open interface; adding Sprint 2's `ZoneAffinityStrategy` requires only implementing this interface and registering the component bean.  
* **Deliberate Exclusions**: We consciously chose not to build full morning dispatch order creation workflows or automated assignment execution. I deferred automated assignment execution because the **agentic re-planning loop** is an operational correctness requirement, whereas automated execution without human-in-the-loop validation risks cascading delivery failures if an AI miscalculates local street constraints. Queuing suggestions (`PENDING`) for ops approval (`ACCEPTED`/`REJECTED`) is a deliberate architectural safety boundary.

**Tradeoffs accepted**
Including placeholder fields on domain entities means the data model contains properties that are not fully exploited by Sprint 1's core routing logic, which may appear redundant to a developer unfamiliar with the Sprint 2 roadmap. Furthermore, deferring automated assignment execution places a continuous operational burden on managers to actively click "Accept" on pending suggestions, trading automated speed for guaranteed operational accuracy.
