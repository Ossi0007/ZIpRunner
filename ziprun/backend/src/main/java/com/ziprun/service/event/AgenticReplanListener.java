package com.ziprun.service.event;

import com.ziprun.domain.*;
import com.ziprun.repository.AgentRepository;
import com.ziprun.repository.OrderRepository;
import com.ziprun.repository.ReassignmentSuggestionRepository;
import com.ziprun.service.strategy.RoutingEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class AgenticReplanListener {

    private static final Logger logger = LoggerFactory.getLogger(AgenticReplanListener.class);

    private final OrderRepository orderRepository;
    private final AgentRepository agentRepository;
    private final ReassignmentSuggestionRepository suggestionRepository;
    private final RoutingEngine routingEngine;

    public AgenticReplanListener(OrderRepository orderRepository, AgentRepository agentRepository,
                                 ReassignmentSuggestionRepository suggestionRepository, RoutingEngine routingEngine) {
        this.orderRepository = orderRepository;
        this.agentRepository = agentRepository;
        this.suggestionRepository = suggestionRepository;
        this.routingEngine = routingEngine;
        logger.info("[AgenticReplanListener] Asynchronous Event Listener initialized successfully.");
    }

    @Async
    @EventListener
    @Transactional
    public void handleAgentOfflineEvent(AgentOfflineEvent event) {
        String agentId = event.getAgentId();
        logger.info("[AgenticReplanListener] ########################################################");
        logger.info("[AgenticReplanListener] ASYNC EVENT INTERCEPTED: AgentOfflineEvent received for Agent ID: '{}'", agentId);
        logger.info("[AgenticReplanListener] Executing on async background thread: {}", Thread.currentThread().getName());

        // --- CHECK FOR TOTAL FLEET OUTAGE ---
        List<Agent> onlineAgents = agentRepository.findAll().stream()
                .filter(a -> a.getStatus() != AgentStatus.OFFLINE)
                .toList();

        if (onlineAgents.isEmpty()) {
            logger.error("[AgenticReplanListener] TOTAL FLEET OUTAGE DETECTED: All agents are currently OFFLINE. No agents available to receive reassignments.");

            // Wipe out any stale pending suggestions across the board
            List<ReassignmentSuggestion> allPending = suggestionRepository.findByStatus(SuggestionStatus.PENDING);
            for (ReassignmentSuggestion p : allPending) {
                p.setStatus(SuggestionStatus.REJECTED);
                suggestionRepository.save(p);
            }

            // Reset orders back to ASSIGNED so they reflect no active pending suggestions
            List<Order> allOrders = orderRepository.findAll();
            for (Order o : allOrders) {
                if (o.getStatus() == OrderStatus.REASSIGNMENT_PENDING) {
                    o.setStatus(OrderStatus.ASSIGNED);
                    orderRepository.save(o);
                }
            }

            logger.info("[AgenticReplanListener] Total fleet outage handled cleanly. Aborting agentic loop.");
            logger.info("[AgenticReplanListener] ########################################################");
            return;
        }

        // --- STAGE 1: INVALIDATE STALE RECOMMENDATIONS ---
        logger.info("[AgenticReplanListener] STAGE 1: Scanning for existing PENDING suggestions that recommended the newly offline Agent '{}'...", agentId);
        List<ReassignmentSuggestion> staleSuggestions = suggestionRepository.findByStatus(SuggestionStatus.PENDING).stream()
                .filter(s -> s.getRecommendedAgentId().equalsIgnoreCase(agentId))
                .toList();

        logger.info("[AgenticReplanListener] Discoveries -> Found {} stale suggestion(s) where recommended agent is now OFFLINE.", staleSuggestions.size());

        for (ReassignmentSuggestion stale : staleSuggestions) {
            logger.info("[AgenticReplanListener] Invalidating stale suggestion ID {} for Order '{}'. Setting status to REJECTED.", stale.getId(), stale.getOrderId());
            stale.setStatus(SuggestionStatus.REJECTED);
            suggestionRepository.save(stale);

            orderRepository.findById(stale.getOrderId()).ifPresent(order -> {
                logger.info("[AgenticReplanListener] Re-evaluating Order '{}' with active online fleet...", order.getId());
                order.setStatus(OrderStatus.ASSIGNED);
                orderRepository.save(order);
                try {
                    routingEngine.generateAndPersistSuggestion(order, TriggerReason.AGENT_OFFLINE);
                } catch (Exception e) {
                    logger.warn("[AgenticReplanListener] Re-evaluation failed for Order '{}': {}", order.getId(), e.getMessage());
                }
            });
        }

        // --- STAGE 2: PROCESS STRANDED ORDERS (BOTH ASSIGNED AND REASSIGNED) ---
        logger.info("[AgenticReplanListener] STAGE 2: Scanning OrderRepository for stranded orders currently assigned to OFFLINE Agent '{}'...", agentId);
        List<Order> strandedOrders = orderRepository.findAll().stream()
                .filter(o -> o.getAssignedAgentId().equalsIgnoreCase(agentId) &&
                        (o.getStatus() == OrderStatus.ASSIGNED || o.getStatus() == OrderStatus.REASSIGNED))
                .toList();

        logger.info("[AgenticReplanListener] Discoveries -> Identified {} stranded order(s) requiring emergency re-planning.", strandedOrders.size());

        for (Order order : strandedOrders) {
            logger.info("[AgenticReplanListener] --- Processing Stranded Order ID: '{}' ({}) ---", order.getId(), order.getDescription());

            List<ReassignmentSuggestion> existingSuggestions = suggestionRepository
                    .findByOrderIdAndStatusAndTriggerReason(order.getId(), SuggestionStatus.PENDING, TriggerReason.AGENT_OFFLINE);

            if (!existingSuggestions.isEmpty()) {
                logger.info("[AgenticReplanListener] DUPLICATE DETECTED: Order '{}' already has a PENDING AGENT_OFFLINE suggestion (ID: {}). Skipping.",
                        order.getId(), existingSuggestions.get(0).getId());
                continue;
            }

            try {
                logger.info("[AgenticReplanListener] Invoking RoutingEngine for Order '{}' with trigger AGENT_OFFLINE...", order.getId());
                routingEngine.generateAndPersistSuggestion(order, TriggerReason.AGENT_OFFLINE);
                logger.info("[AgenticReplanListener] Successfully completed re-planning loop for Order '{}'.", order.getId());
            } catch (Exception e) {
                logger.error("[AgenticReplanListener] ERROR during agentic re-planning loop for Order '{}'! Error: {}", order.getId(), e.getMessage());
            }
        }

        logger.info("[AgenticReplanListener] Agentic Re-planning Loop fully completed for OFFLINE Agent: '{}'", agentId);
        logger.info("[AgenticReplanListener] ########################################################");
    }

    @Async
    @EventListener
    @Transactional
    public void handleAgentOnlineEvent(AgentOnlineEvent event) {
        String agentId = event.getAgentId();
        logger.info("[AgenticReplanListener] ********************************************************");
        logger.info("[AgenticReplanListener] ASYNC EVENT INTERCEPTED: AgentOnlineEvent received for newly AVAILABLE Agent ID: '{}'", agentId);
        logger.info("[AgenticReplanListener] Executing reactive self-healing loop on async background thread: {}", Thread.currentThread().getName());

        // Scan for existing PENDING suggestions that are currently BLOCKED (recommended agent is OFFLINE or at MAX CAPACITY)
        logger.info("[AgenticReplanListener] Scanning for existing PENDING suggestions that are blocked waiting on an unavailable or fully-loaded agent...");
        List<ReassignmentSuggestion> blockedSuggestions = suggestionRepository.findByStatus(SuggestionStatus.PENDING).stream()
                .filter(s -> {
                    Agent recAgent = agentRepository.findById(s.getRecommendedAgentId()).orElse(null);
                    if (recAgent == null || recAgent.getStatus() == AgentStatus.OFFLINE) return true;
                    int maxCap = recAgent.getMaxCapacity() != null ? recAgent.getMaxCapacity() : 5;
                    return recAgent.getActiveOrderCount() >= maxCap;
                })
                .toList();

        logger.info("[AgenticReplanListener] Discoveries -> Found {} blocked/stale suggestion(s) that can be healed by newly AVAILABLE Agent '{}'.", blockedSuggestions.size(), agentId);

        for (ReassignmentSuggestion blocked : blockedSuggestions) {
            logger.info("[AgenticReplanListener] Self-healing blocked suggestion ID {} for Order '{}'. Setting status to REJECTED.", blocked.getId(), blocked.getOrderId());
            blocked.setStatus(SuggestionStatus.REJECTED);
            suggestionRepository.save(blocked);

            orderRepository.findById(blocked.getOrderId()).ifPresent(order -> {
                logger.info("[AgenticReplanListener] Re-evaluating Order '{}' to utilize newly online Agent '{}'...", order.getId(), agentId);
                order.setStatus(OrderStatus.ASSIGNED);
                orderRepository.save(order);
                try {
                    routingEngine.generateAndPersistSuggestion(order, TriggerReason.AGENT_OFFLINE);
                    logger.info("[AgenticReplanListener] Successfully self-healed Order '{}'. New recommendation queued.", order.getId());
                } catch (Exception e) {
                    logger.warn("[AgenticReplanListener] Self-healing re-evaluation failed for Order '{}': {}", order.getId(), e.getMessage());
                }
            });
        }

        logger.info("[AgenticReplanListener] Reactive Self-Healing Loop fully completed for Agent: '{}'", agentId);
        logger.info("[AgenticReplanListener] ********************************************************");
    }
}
