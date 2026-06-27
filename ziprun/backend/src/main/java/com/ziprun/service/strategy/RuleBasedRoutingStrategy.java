package com.ziprun.service.strategy;

import com.ziprun.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Component
public class RuleBasedRoutingStrategy implements RoutingStrategy {

    private static final Logger logger = LoggerFactory.getLogger(RuleBasedRoutingStrategy.class);

    @Override
    public String getStrategyName() {
        return "RULE_BASED";
    }

    @Override
    public ReassignmentSuggestion generateSuggestion(Order order, List<Agent> availableAgents, TriggerReason triggerReason) {
        logger.info("[RuleBasedRoutingStrategy] --- STARTING RULE-BASED ROUTING STRATEGY EVALUATION ---");
        logger.info("[RuleBasedRoutingStrategy] Evaluating Order ID: '{}' | Available Agents Count: {}", order.getId(), availableAgents.size());

        if (availableAgents == null || availableAgents.isEmpty()) {
            logger.error("[RuleBasedRoutingStrategy] Fatal Error: No available agents provided for routing Order: {}", order.getId());
            throw new IllegalStateException("No available agents found for routing Order: " + order.getId());
        }

        logger.info("[RuleBasedRoutingStrategy] Scanning available agent roster to identify candidate with lowest active order count...");
        
        // Rule: pick the available agent carrying the fewest active orders
        Agent bestAgent = availableAgents.stream()
                .min(Comparator.comparingInt(Agent::getActiveOrderCount))
                .orElse(availableAgents.get(0));

        logger.info("[RuleBasedRoutingStrategy] Selected optimal candidate -> Agent: {} ({}) | Active Orders: {}", 
                bestAgent.getId(), bestAgent.getName(), bestAgent.getActiveOrderCount());

        String reasoning = String.format("Rule-based Strategy: Selected agent %s (%s) who currently has the lowest active order count (%d active orders).",
                bestAgent.getId(), bestAgent.getName(), bestAgent.getActiveOrderCount());

        if (order.getZone() != null && bestAgent.getZone() != null) {
            logger.debug("[RuleBasedRoutingStrategy] Including geographical zone affinity check in reasoning text.");
            reasoning += String.format(" Order Zone: %s | Agent Zone: %s.", order.getZone(), bestAgent.getZone());
        }

        logger.info("[RuleBasedRoutingStrategy] Successfully constructed Rule-based ReassignmentSuggestion for Order: {}", order.getId());

        return new ReassignmentSuggestion(
                order.getId(),
                bestAgent.getId(),
                bestAgent.getName(),
                0.95, // High deterministic confidence
                reasoning,
                SuggestionStatus.PENDING,
                triggerReason,
                LocalDateTime.now()
        );
    }
}
