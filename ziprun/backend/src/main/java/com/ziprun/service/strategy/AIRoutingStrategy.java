package com.ziprun.service.strategy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ziprun.domain.*;
import com.ziprun.repository.OrderRepository;
import com.ziprun.service.ai.LLMGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class AIRoutingStrategy implements RoutingStrategy {

    private static final Logger logger = LoggerFactory.getLogger(AIRoutingStrategy.class);

    private final LLMGateway llmGateway;
    private final RuleBasedRoutingStrategy ruleBasedRoutingStrategy;
    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    public AIRoutingStrategy(LLMGateway llmGateway, RuleBasedRoutingStrategy ruleBasedRoutingStrategy,
                             OrderRepository orderRepository, ObjectMapper objectMapper) {
        this.llmGateway = llmGateway;
        this.ruleBasedRoutingStrategy = ruleBasedRoutingStrategy;
        this.orderRepository = orderRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getStrategyName() {
        return "AI";
    }

    @Override
    public ReassignmentSuggestion generateSuggestion(Order order, List<Agent> availableAgents, TriggerReason triggerReason) {
        logger.info("[AIRoutingStrategy] --- STARTING AI ROUTING STRATEGY EVALUATION ---");
        logger.info("[AIRoutingStrategy] Evaluating Order ID: '{}' | Trigger Reason: '{}' | Available Agents Count: {}", 
                order.getId(), triggerReason, availableAgents.size());

        try {
            String prompt;
            if (triggerReason == TriggerReason.AGENT_OFFLINE) {
                logger.info("[AIRoutingStrategy] Context detected: AGENT_OFFLINE. Constructing emergency fleet recovery prompt.");
                prompt = buildAgentOfflinePrompt(order, availableAgents);
            } else {
                logger.info("[AIRoutingStrategy] Context detected: INITIAL. Constructing standard on-demand dispatch prompt.");
                prompt = buildInitialPrompt(order, availableAgents);
            }

            logger.info("[AIRoutingStrategy] Dispatching constructed prompt to LLMGateway...");
            String rawResponse = llmGateway.callLLM(prompt);
            logger.info("[AIRoutingStrategy] Received raw response from LLMGateway. Commencing JSON cleanup and parsing.");

            // Clean markdown code blocks if present
            String cleanedJson = cleanJsonResponse(rawResponse);
            logger.debug("[AIRoutingStrategy] Cleaned JSON string ready for ObjectMapper: {}", cleanedJson);

            JsonNode jsonNode = objectMapper.readTree(cleanedJson);
            String recommendedAgentId = jsonNode.has("recommendedAgentId") ? jsonNode.get("recommendedAgentId").asText() : null;
            double confidenceScore = jsonNode.has("confidenceScore") ? jsonNode.get("confidenceScore").asDouble() : 0.85;
            String reasoning = jsonNode.has("reasoning") ? jsonNode.get("reasoning").asText() : "AI determined optimal match.";

            logger.info("[AIRoutingStrategy] Parsed AI fields -> Recommended Agent: '{}' | Confidence: {} | Reasoning preview: '{}...'", 
                    recommendedAgentId, confidenceScore, reasoning.substring(0, Math.min(reasoning.length(), 60)));

            // Validate against available agent list to avoid hallucinations
            logger.info("[AIRoutingStrategy] Validating recommended Agent ID '{}' against active online agent roster...", recommendedAgentId);
            Optional<Agent> matchingAgent = availableAgents.stream()
                    .filter(a -> a.getId().equalsIgnoreCase(recommendedAgentId))
                    .findFirst();

            if (matchingAgent.isEmpty()) {
                logger.warn("[AIRoutingStrategy] VALIDATION FAILED: LLM hallucinated or returned unlisted Agent ID: '{}'. Triggering automated fallback to Rule-based strategy.", recommendedAgentId);
                return invokeFallback(order, availableAgents, triggerReason, "LLM returned invalid/hallucinated agent ID: " + recommendedAgentId);
            }

            Agent agent = matchingAgent.get();
            logger.info("[AIRoutingStrategy] Validation successful. Matched Agent: {} ({}). Building final ReassignmentSuggestion.", agent.getId(), agent.getName());

            return new ReassignmentSuggestion(
                    order.getId(),
                    agent.getId(),
                    agent.getName(),
                    confidenceScore,
                    "AI Advisor: " + reasoning,
                    SuggestionStatus.PENDING,
                    triggerReason,
                    LocalDateTime.now()
            );

        } catch (Exception e) {
            logger.warn("[AIRoutingStrategy] EXECUTION EXCEPTION: AI Routing Strategy failed ({}). Triggering automated fallback to Rule-based strategy.", e.getMessage(), e);
            return invokeFallback(order, availableAgents, triggerReason, e.getMessage());
        }
    }

    private String buildInitialPrompt(Order order, List<Agent> availableAgents) {
        StringBuilder roster = new StringBuilder();
        for (Agent a : availableAgents) {
            roster.append(String.format("- ID: %s, Name: %s, Active Orders: %d, Zone: %s\n",
                    a.getId(), a.getName(), a.getActiveOrderCount(), a.getZone()));
        }

        logger.debug("[AIRoutingStrategy] Building Initial Prompt for Order {} with {} available agents.", order.getId(), availableAgents.size());
        return String.format("""
                You are an expert AI logistics dispatch advisor for ZipRun.
                
                SITUATION:
                We need to assign a new delivery order to the optimal agent from our available roster. This is an initial on-demand assignment request.
                
                ORDER DETAILS:
                - Order ID: %s
                - Description: %s
                - Current Status: %s
                - Target Zone: %s
                - Weight Class: %s
                
                AVAILABLE AGENT ROSTER:
                %s
                
                INSTRUCTIONS:
                Analyze the order details and compare them against the available agents. Consider active order loads, zone alignments, and fair distribution.
                
                You MUST respond strictly in valid JSON format with exactly the following three keys:
                {
                  "recommendedAgentId": "AGT-XXX",
                  "confidenceScore": 0.92,
                  "reasoning": "A concise, professional plain-English explanation suitable for an ops manager."
                }
                Do not include any markdown formatting, code blocks, or extra text outside the JSON object.
                """,
                order.getId(), order.getDescription(), order.getStatus(), order.getZone(), order.getWeightClass(),
                roster.toString());
    }

    private String buildAgentOfflinePrompt(Order order, List<Agent> availableAgents) {
        String failedAgentId = order.getAssignedAgentId();
        int strandedOrdersCount = orderRepository.findByAssignedAgentIdAndStatus(failedAgentId, OrderStatus.ASSIGNED).size();
        if (strandedOrdersCount == 0) strandedOrdersCount = 1; // Guarantee at least current order is counted

        logger.info("[AIRoutingStrategy] Emergency Re-plan Context -> Failed Agent: '{}' | Total stranded orders identified: {}", failedAgentId, strandedOrdersCount);

        StringBuilder roster = new StringBuilder();
        for (Agent a : availableAgents) {
            roster.append(String.format("- ID: %s, Name: %s, Active Orders: %d, Zone: %s, Max Capacity: %d\n",
                    a.getId(), a.getName(), a.getActiveOrderCount(), a.getZone(), a.getMaxCapacity()));
        }

        return String.format("""
                You are an expert AI logistics recovery advisor for ZipRun.
                
                CRITICAL RECOVERY SITUATION:
                Delivery Agent '%s' has unexpectedly gone OFFLINE mid-shift (due to illness, bike breakdown, or emergency).
                There are currently %d stranded order(s) assigned to this offline agent that require immediate emergency re-planning.
                
                AFFECTED ORDER TO REASSIGN:
                - Order ID: %s
                - Description: %s
                - Zone: %s
                - Weight Class: %s
                - SLA Deadline: %s
                
                AVAILABLE RECOVERY AGENT ROSTER:
                %s
                
                INSTRUCTIONS:
                Since this is an emergency recovery, prioritize agents who have immediate spare capacity (Active Orders < Max Capacity) and geographical proximity to the target zone to prevent SLA breaches on stranded orders.
                
                You MUST respond strictly in valid JSON format with exactly the following three keys:
                {
                  "recommendedAgentId": "AGT-XXX",
                  "confidenceScore": 0.89,
                  "reasoning": "A concise, professional plain-English explanation explaining why this agent is the best choice to recover the stranded order."
                }
                Do not include any markdown formatting, code blocks, or extra text outside the JSON object.
                """,
                failedAgentId, strandedOrdersCount,
                order.getId(), order.getDescription(), order.getZone(), order.getWeightClass(), order.getSlaDeadline(),
                roster.toString());
    }

    private String cleanJsonResponse(String raw) {
        logger.debug("[AIRoutingStrategy] Stripping markdown formatting wrappers from raw LLM response...");
        String cleaned = raw.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7);
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        return cleaned.trim();
    }

    private ReassignmentSuggestion invokeFallback(Order order, List<Agent> availableAgents, TriggerReason triggerReason, String errorMsg) {
        logger.warn("[AIRoutingStrategy] --- EXECUTING AUTOMATED FALLBACK TO RULE_BASED STRATEGY ---");
        logger.warn("[AIRoutingStrategy] Fallback triggered due to error: {}", errorMsg);
        
        ReassignmentSuggestion fallbackSuggestion = ruleBasedRoutingStrategy.generateSuggestion(order, availableAgents, triggerReason);
        fallbackSuggestion.setReasoning(fallbackSuggestion.getReasoning() + " [Note: Gracefully fell back to Rule-based Strategy due to AI Gateway unavailability: " + errorMsg + "]");
        fallbackSuggestion.setConfidenceScore(0.70); // Adjusted for fallback indication
        
        logger.info("[AIRoutingStrategy] Fallback suggestion generated successfully for Agent: {} ({}).", fallbackSuggestion.getRecommendedAgentId(), fallbackSuggestion.getRecommendedAgentName());
        return fallbackSuggestion;
    }
}
