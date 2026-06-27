package com.ziprun.service.strategy;

import com.ziprun.config.RoutingConfig;
import com.ziprun.domain.*;
import com.ziprun.repository.AgentRepository;
import com.ziprun.repository.OrderRepository;
import com.ziprun.repository.ReassignmentSuggestionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RoutingEngine {

    private static final Logger logger = LoggerFactory.getLogger(RoutingEngine.class);

    private final RoutingConfig routingConfig;
    private final Map<String, RoutingStrategy> strategyMap;
    private final AgentRepository agentRepository;
    private final OrderRepository orderRepository;
    private final ReassignmentSuggestionRepository suggestionRepository;

    public RoutingEngine(RoutingConfig routingConfig, List<RoutingStrategy> strategies,
                         AgentRepository agentRepository, OrderRepository orderRepository,
                         ReassignmentSuggestionRepository suggestionRepository) {
        this.routingConfig = routingConfig;
        this.strategyMap = strategies.stream()
                .collect(Collectors.toMap(RoutingStrategy::getStrategyName, s -> s));
        this.agentRepository = agentRepository;
        this.orderRepository = orderRepository;
        this.suggestionRepository = suggestionRepository;
        logger.info("[RoutingEngine] Initialized with registered strategies: {}", strategyMap.keySet());
    }

    @Transactional
    public ReassignmentSuggestion generateAndPersistSuggestion(Order order, TriggerReason triggerReason) {
        logger.info("[RoutingEngine] ========================================================");
        logger.info("[RoutingEngine] Executing Routing Facade for Order ID: '{}' | Trigger: '{}'", order.getId(), triggerReason);

        logger.info("[RoutingEngine] Querying AgentRepository for all AVAILABLE agents with spare capacity...");
        List<Agent> availableAgents = agentRepository.findByStatus(AgentStatus.AVAILABLE).stream()
                .filter(a -> a.getActiveOrderCount() < (a.getMaxCapacity() != null ? a.getMaxCapacity() : 5))
                .collect(Collectors.toList());
        logger.info("[RoutingEngine] Discovered {} AVAILABLE agents with spare capacity.", availableAgents.size());

        if (availableAgents.isEmpty()) {
            logger.warn("[RoutingEngine] No AVAILABLE agents found with spare capacity! Scanning active fleet for BUSY agents with spare capacity as emergency fallback.");
            availableAgents = agentRepository.findAll().stream()
                    .filter(a -> a.getStatus() != AgentStatus.OFFLINE && a.getActiveOrderCount() < (a.getMaxCapacity() != null ? a.getMaxCapacity() : 5))
                    .collect(Collectors.toList());
            logger.info("[RoutingEngine] Fallback fleet scan returned {} online agents with remaining capacity.", availableAgents.size());

            if (availableAgents.isEmpty()) {
                logger.error("[RoutingEngine] Fatal Error: All online agents have reached their maximum order limit capacity. Cannot reassign Order: {}", order.getId());
                throw new IllegalStateException("All online agents have reached their maximum order limit capacity. Cannot reassign Order: " + order.getId() + " until active orders are delivered or more agents are brought online.");
            }
        }

        String activeStrategyKey = routingConfig.getActiveStrategy();
        logger.info("[RoutingEngine] Reading active strategy from RoutingConfig: '{}'", activeStrategyKey);

        RoutingStrategy activeStrategy = strategyMap.get(activeStrategyKey);
        if (activeStrategy == null) {
            logger.warn("[RoutingEngine] Strategy '{}' not found in registry. Defaulting to RULE_BASED.", activeStrategyKey);
            activeStrategy = strategyMap.get("RULE_BASED");
        }

        logger.info("[RoutingEngine] Delegating evaluation to Strategy Bean: {}", activeStrategy.getClass().getSimpleName());
        ReassignmentSuggestion suggestion = activeStrategy.generateSuggestion(order, availableAgents, triggerReason);

        logger.info("[RoutingEngine] Saving ReassignmentSuggestion to repository...");
        ReassignmentSuggestion savedSuggestion = suggestionRepository.save(suggestion);
        logger.info("[RoutingEngine] Persisted ReassignmentSuggestion ID: {}", savedSuggestion.getId());

        logger.info("[RoutingEngine] Updating Order '{}' status from {} to REASSIGNMENT_PENDING...", order.getId(), order.getStatus());
        order.setStatus(OrderStatus.REASSIGNMENT_PENDING);
        orderRepository.save(order);

        logger.info("[RoutingEngine] RoutingEngine workflow complete for Order: {}", order.getId());
        logger.info("[RoutingEngine] ========================================================");
        return savedSuggestion;
    }
}
