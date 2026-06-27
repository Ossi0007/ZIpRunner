package com.ziprun.service;

import com.ziprun.domain.*;
import com.ziprun.dto.SuggestionUpdateRequest;
import com.ziprun.repository.AgentRepository;
import com.ziprun.repository.OrderRepository;
import com.ziprun.repository.ReassignmentSuggestionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReassignmentService {

    private static final Logger logger = LoggerFactory.getLogger(ReassignmentService.class);

    private final ReassignmentSuggestionRepository suggestionRepository;
    private final OrderRepository orderRepository;
    private final AgentRepository agentRepository;

    public ReassignmentService(ReassignmentSuggestionRepository suggestionRepository, OrderRepository orderRepository, AgentRepository agentRepository) {
        this.suggestionRepository = suggestionRepository;
        this.orderRepository = orderRepository;
        this.agentRepository = agentRepository;
        logger.info("[ReassignmentService] Initialized successfully.");
    }

    @Transactional(readOnly = true)
    public List<ReassignmentSuggestion> getSuggestions(String status) {
        logger.debug("[ReassignmentService] Fetching suggestions with status filter: '{}'", status);
        if (status != null && !status.isBlank()) {
            SuggestionStatus suggestionStatus = SuggestionStatus.valueOf(status.toUpperCase());
            return suggestionRepository.findByStatus(suggestionStatus);
        }
        return suggestionRepository.findAll();
    }

    @Transactional
    public ReassignmentSuggestion updateSuggestionStatus(Long id, SuggestionUpdateRequest request) {
        logger.info("[ReassignmentService] ========================================================");
        logger.info("[ReassignmentService] Processing status update for Suggestion ID: {} -> Action: {}", id, request.getStatus());

        ReassignmentSuggestion suggestion = suggestionRepository.findById(id)
                .orElseThrow(() -> {
                    logger.error("[ReassignmentService] Update failed: Suggestion ID {} not found.", id);
                    return new IllegalArgumentException("Suggestion not found: " + id);
                });

        if (suggestion.getStatus() != SuggestionStatus.PENDING) {
            logger.error("[ReassignmentService] Update failed: Suggestion ID {} is already {} and cannot be modified.", id, suggestion.getStatus());
            throw new IllegalStateException("Suggestion is already " + suggestion.getStatus() + " and cannot be updated.");
        }

        SuggestionStatus newStatus = request.getStatus();
        suggestion.setStatus(newStatus);
        ReassignmentSuggestion savedSuggestion = suggestionRepository.save(suggestion);
        logger.info("[ReassignmentService] Persisted Suggestion ID {} status as {}.", id, newStatus);

        Order order = orderRepository.findById(suggestion.getOrderId())
                .orElseThrow(() -> {
                    logger.error("[ReassignmentService] Associated Order ID '{}' not found in database.", suggestion.getOrderId());
                    return new IllegalStateException("Associated Order not found: " + suggestion.getOrderId());
                });

        if (newStatus == SuggestionStatus.ACCEPTED) {
            String previousAgentId = order.getAssignedAgentId();
            String newAgentId = suggestion.getRecommendedAgentId();

            logger.info("[ReassignmentService] ACTION: ACCEPTED. Evaluating domain constraints for new Agent '{}'...", newAgentId);

            // Defensive Backend Check: Verify Recommended Agent exists, is online, and has spare capacity
            Agent newAgent = agentRepository.findById(newAgentId)
                    .orElseThrow(() -> new IllegalStateException("Recommended Agent not found in database: " + newAgentId));

            if (newAgent.getStatus() == AgentStatus.OFFLINE) {
                throw new IllegalStateException("Agent " + newAgent.getName() + " is currently OFFLINE. Cannot commit order reassignment.");
            }

            int maxCap = newAgent.getMaxCapacity() != null ? newAgent.getMaxCapacity() : 5;
            if (newAgent.getActiveOrderCount() >= maxCap) {
                logger.error("[ReassignmentService] Domain validation failed: Agent {} has reached max capacity ({} / {}).", newAgent.getName(), newAgent.getActiveOrderCount(), maxCap);
                throw new IllegalStateException("Agent " + newAgent.getName() + " has already reached maximum order limit capacity (" + maxCap + " orders). Cannot accept reassignment.");
            }

            logger.info("[ReassignmentService] Domain validation successful. Committing order reassignment: Order '{}' transitioning from Agent '{}' to Agent '{}'.",
                    order.getId(), previousAgentId, newAgentId);

            // Update Order
            order.setAssignedAgentId(newAgentId);
            order.setStatus(OrderStatus.REASSIGNED);
            orderRepository.save(order);
            logger.info("[ReassignmentService] Order '{}' status updated to REASSIGNED.", order.getId());

            // Decrement old agent active order count
            logger.info("[ReassignmentService] Updating load for previous Agent '{}'...", previousAgentId);
            agentRepository.findById(previousAgentId).ifPresent(oldAgent -> {
                int oldLoad = oldAgent.getActiveOrderCount();
                oldAgent.setActiveOrderCount(Math.max(0, oldAgent.getActiveOrderCount() - 1));
                if (oldAgent.getStatus() == AgentStatus.BUSY && oldAgent.getActiveOrderCount() < (oldAgent.getMaxCapacity() != null ? oldAgent.getMaxCapacity() : 5)) {
                    logger.info("[ReassignmentService] Previous Agent '{}' dropped below max capacity. Automatically transitioning status to AVAILABLE.", oldAgent.getId());
                    oldAgent.setStatus(AgentStatus.AVAILABLE);
                }
                agentRepository.save(oldAgent);
                logger.info("[ReassignmentService] Previous Agent '{}' load updated: {} -> {}", oldAgent.getId(), oldLoad, oldAgent.getActiveOrderCount());
            });

            // Increment new agent active order count
            logger.info("[ReassignmentService] Updating load for newly assigned Agent '{}'...", newAgentId);
            int oldLoad = newAgent.getActiveOrderCount();
            newAgent.setActiveOrderCount(newAgent.getActiveOrderCount() + 1);
            if (newAgent.getStatus() == AgentStatus.AVAILABLE && newAgent.getActiveOrderCount() >= maxCap) {
                logger.info("[ReassignmentService] New Agent '{}' reached max capacity. Automatically transitioning status to BUSY.", newAgent.getId());
                newAgent.setStatus(AgentStatus.BUSY);
            }
            agentRepository.save(newAgent);
            logger.info("[ReassignmentService] New Agent '{}' load updated: {} -> {}", newAgent.getId(), oldLoad, newAgent.getActiveOrderCount());

        } else if (newStatus == SuggestionStatus.REJECTED) {
            logger.info("[ReassignmentService] ACTION: REJECTED. Reverting Order '{}' status from REASSIGNMENT_PENDING back to ASSIGNED.", order.getId());
            order.setStatus(OrderStatus.ASSIGNED);
            orderRepository.save(order);
            logger.info("[ReassignmentService] Order '{}' reverted successfully. Ready for manual handling or secondary AI suggestion.", order.getId());
        }

        logger.info("[ReassignmentService] ========================================================");
        return savedSuggestion;
    }
}
