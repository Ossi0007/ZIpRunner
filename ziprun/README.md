# ZipRun — Reactive Reassignment Engine & AI Advisor

**ZipRun** is an advanced reactive reassignment engine and AI advisor built to handle mid-day delivery fleet disruptions autonomously. When delivery agents go offline due to emergencies or breakdowns, ZipRun immediately spots affected orders, utilizes a pluggable AI / Rule-based routing engine to determine optimal reassignments, and queues actionable, plain-English suggestions for operations managers to review and approve.

---

## Architecture Overview

```
 ┌────────────────────────┐      ┌─────────────────────────┐
 │   Agent Status PATCH   ├─────►│  AgentService (Sync)    │
 └────────────────────────┘      └────────────┬────────────┘
                                              │ Publishes AgentOfflineEvent
                                              ▼
 ┌────────────────────────┐      ┌─────────────────────────┐
 │ Ops Dashboard (React)  │      │ AgenticReplanListener   │
 │   Polls suggestions    │      │    (@Async Event Loop)  │
 └───────────▲────────────┘      └────────────┬────────────┘
             │                                │ Invokes
             │                                ▼
 ┌───────────┴────────────┐      ┌─────────────────────────┐
 │ ReassignmentSuggestion │◄─────┤ RoutingEngine (Facade)  │
 └────────────────────────┘      └────────────┬────────────┘
                                              │ Switchable at Runtime
                       ┌──────────────────────┴──────────────────────┐
                       ▼                                             ▼
          ┌─────────────────────────┐                   ┌─────────────────────────┐
          │ AIRoutingStrategy (LLM) │                   │ RuleBasedRoutingStrategy│
          └─────────────────────────┘                   └─────────────────────────┘
```

### Key Capabilities
1. **Domain Model (`T-1`)**: Clean JPA entities (`Order`, `Agent`, `ReassignmentSuggestion`) modeling comprehensive lifecycle state machines (`ASSIGNED` → `REASSIGNMENT_PENDING` → `REASSIGNED` → `DELIVERED`). Includes extensibility placeholder fields for Sprint 2 (zones, weight classes, SLAs).
2. **Pluggable Routing Engine (`T-2`)**: Dynamic strategy pattern supporting both `RULE_BASED` (lowest active order load) and `AI` routing strategies. Fully switchable at runtime via a REST endpoint (`PUT /api/config/strategy`) without restarting the JVM.
3. **AI Routing Advisor (`T-3`)**: Integrates with Gemini, Groq, and Ollama using distinct context-aware prompts for initial assignments versus emergency agent offline recovery. Features robust validation, error handling, and graceful fallback to the rule-based strategy if the LLM is unavailable. Supports Server-Sent Events (SSE) streaming for real-time AI reasoning.
4. **Agentic Re-Planning Loop (`T-4`)**: Decoupled, fully asynchronous event loop driven by Spring Domain Events (`@EventListener` + `@Async`). Notices offline agents instantly, determines stranded orders, avoids duplicate suggestion generation, and queues actionable recommendations without blocking API request threads.
5. **Full Ops Interface (`T-5`)**: A responsive React 18 dashboard built with Vite and Tailwind CSS. Features live pending suggestion cards with verbatim AI reasoning, visual badges for agentic re-plans (`AGENT_OFFLINE`), active agent load rosters, strategy toggle controls, and simulation actions to easily trigger agent offline events.

---

## Repository Structure

```
ziprun/
├── ADR.md                        # Architecture Decision Records
├── README.md                     # Documentation & Run Guide
├── backend/                      # Spring Boot 3.2+ Backend Application
│   ├── pom.xml
│   └── src/main/
│       ├── resources/
│       │   ├── application.properties # H2, LLM config & active strategy
│       │   └── data.sql               # Automated H2 seed data
│       └── java/com/ziprun/
│           ├── ZipRunApplication.java # Main Entry Point with @EnableAsync
│           ├── config/                # Runtime Strategy & CORS configuration
│           ├── controller/            # REST Endpoints (Orders, Agents, Suggestions, Config)
│           ├── domain/                # Entities & State Machine Enums
│           ├── dto/                   # Request/Response DTOs
│           ├── repository/            # Spring Data JPA Repositories
│           └── service/               # Core business logic, Event loop & AI Strategies
└── frontend/                     # React 18 / Vite Web Dashboard
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── components/           # Navbar, Dashboard, PendingSuggestions, AgentRoster, DispatchBoard
        └── services/             # API Client connecting to backend
```

---

## Quickstart Guide

### 1. Prerequisites
- **Java 17** or higher
- **Node.js 18** or higher
- **Maven** (optional, standard Maven commands apply)
- **LLM API Key** (Gemini or Groq, or local Ollama instance)

### 2. Configure Backend
Open `backend/src/main/resources/application.properties` and set your preferred LLM provider and API key:
```properties
llm.provider=gemini
llm.api-key=YOUR_GEMINI_API_KEY
llm.model=gemini-1.5-flash
llm.base-url=https://generativelanguage.googleapis.com
```
*(Note: If no valid API key is set or the LLM encounters a network timeout, ZipRun will seamlessly and gracefully degrade to the `RuleBasedRoutingStrategy`.)*

### 3. Run Backend (Spring Boot)
Navigate to the `backend` directory and start the Spring Boot application:
```bash
cd backend
mvn spring-boot:run
```
The backend will launch on `http://localhost:8080`, automatically executing `data.sql` to seed the H2 in-memory database with 5 agents and 8 pre-assigned orders.

### 4. Run Frontend (React 18 / Vite)
Open a separate terminal, navigate to the `frontend` directory, install dependencies, and start the Vite development server:
```bash
cd frontend
npm install
npm run dev
```
Open your browser to `http://localhost:5173` (or the port shown by Vite) to access the ZipRun Operations Dashboard.

---

## Live Walkthrough & Demo Guide

To demonstrate the full end-to-end functionality during a live walkthrough or demo video, follow these clear steps:

### Step 1: Explore the Active State & Strategy Switcher
- View the **Agent Roster** on the dashboard. You will see 5 agents (`Priya Sharma`, `Rahul Verma`, `Ananya Iyer`, `Kiran Nair`, `Deepak Mehta`) with their active order counts and statuses.
- View the **Dispatch Board** showing all 8 seeded orders in `ASSIGNED` state.
- Notice the **Strategy Toggle** in the navigation bar. You can click to instantly toggle between `RULE_BASED` and `AI` routing strategies at runtime.

### Step 2: Trigger an Initial On-Demand Suggestion
- In the Dispatch Board or via API, click **"Suggest Reassignment"** for any `ASSIGNED` order (e.g., `ORD-001`).
- The system invokes the active routing strategy, creates a `ReassignmentSuggestion` with `triggerReason = INITIAL`, and moves the order to `REASSIGNMENT_PENDING`.
- The suggestion appears in the **Pending Suggestions** queue, displaying the recommended agent, confidence score, and plain-English reasoning.

### Step 3: Demonstrate the Agentic Re-Planning Loop (Emergency Simulation)
- In the Agent Roster, locate an agent currently carrying active orders (e.g., `AGT-005: Deepak Mehta`, carrying 3 orders).
- Click the **"Simulate Offline (Agentic Loop)"** button next to Deepak Mehta.
- **What happens under the hood:**
  1. `PATCH /api/agents/AGT-005/status` is sent with status `OFFLINE`.
  2. `AgentService` updates the status in H2, publishes an `AgentOfflineEvent`, and returns the HTTP response immediately.
  3. `AgenticReplanListener` intercepts the event asynchronously in a separate thread pool.
  4. It fetches all 3 orders assigned to `AGT-005`, evaluates available agents (`AGT-002`, `AGT-004`) using the active strategy (AI or Rule-based), and persists 3 suggestions with `triggerReason = AGENT_OFFLINE`.
- **In the UI:** On the next automatic poll (or clicking Refresh), all 3 affected orders instantly appear in the Pending Suggestions view with the prominent purple **`AGENT_OFFLINE (Agentic Re-plan)`** badge!

### Step 4: Approve / Reject Recommendations
- Click **"Accept"** on one of the suggestions.
- `PATCH /api/suggestions/{id}` updates the suggestion to `ACCEPTED`, reassigns the order to the recommended agent, updates both agents' active order counts, and transitions the order to `REASSIGNED`.
- Notice the updated load distribution in the Agent Roster in real time.

---

## Architecture Decision Records (ADR)
For deep technical reasoning regarding our architectural choices, structural seams, concurrency models, and deliberate exclusions, please read the complete [ADR.md](./ADR.md) file included in the root of this repository.
