package com.ziprun.service;

import com.ziprun.domain.*;
import com.ziprun.dto.OrderCreateRequest;
import com.ziprun.repository.AgentRepository;
import com.ziprun.repository.OrderRepository;
import com.ziprun.repository.ReassignmentSuggestionRepository;
import com.ziprun.service.strategy.RoutingEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderService {

    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final AgentRepository agentRepository;
    private final ReassignmentSuggestionRepository suggestionRepository;
    private final RoutingEngine routingEngine;

    public OrderService(OrderRepository orderRepository, AgentRepository agentRepository,
                        ReassignmentSuggestionRepository suggestionRepository, RoutingEngine routingEngine) {
        this.orderRepository = orderRepository;
        this.agentRepository = agentRepository;
        this.suggestionRepository = suggestionRepository;
        this.routingEngine = routingEngine;
        logger.info("[OrderService] Initialized successfully.");
    }

    @Transactional
    public Order createOrder(OrderCreateRequest request) {
        logger.info("[OrderService] Creating new pre-assigned order ID: '{}' for Agent: '{}'", request.getId(), request.getAssignedAgentId());
        
        Agent agent = agentRepository.findById(request.getAssignedAgentId())
                .orElseThrow(() -> {
                    logger.error("[OrderService] Order creation failed: Agent '{}' not found.", request.getAssignedAgentId());
                    return new IllegalArgumentException("Agent not found: " + request.getAssignedAgentId());
                });

        Order order = new Order(
                request.getId(),
                request.getDescription(),
                agent.getId(),
                OrderStatus.ASSIGNED,
                LocalDateTime.now()
        );

        order.setZone(request.getZone() != null ? request.getZone() : agent.getZone());
        order.setWeightClass(request.getWeightClass() != null ? request.getWeightClass() : "MEDIUM");
        order.setCapacityRequired(request.getCapacityRequired() != null ? request.getCapacityRequired() : 1);
        order.setSlaDeadline(LocalDateTime.now().plusHours(2));

        orderRepository.save(order);
        logger.info("[OrderService] Persisted Order '{}' successfully.", order.getId());

        // Update agent active order count
        agent.setActiveOrderCount(agent.getActiveOrderCount() + 1);
        if (agent.getStatus() == AgentStatus.AVAILABLE && agent.getActiveOrderCount() >= (agent.getMaxCapacity() != null ? agent.getMaxCapacity() : 5)) {
            logger.info("[OrderService] Agent '{}' reached max capacity. Automatically transitioning status to BUSY.", agent.getId());
            agent.setStatus(AgentStatus.BUSY);
        }
        agentRepository.save(agent);
        
        logger.info("[OrderService] Order creation complete. Agent '{}' active orders: {}", agent.getId(), agent.getActiveOrderCount());
        return order;
    }

    @Transactional(readOnly = true)
    public List<Order> getOrders(String status) {
        logger.debug("[OrderService] Fetching orders with status filter: '{}'", status);
        List<Order> orders;
        if (status != null && !status.isBlank()) {
            OrderStatus orderStatus = OrderStatus.valueOf(status.toUpperCase());
            orders = orderRepository.findByStatus(orderStatus);
        } else {
            orders = orderRepository.findAll();
        }

        // Attach current PENDING suggestion if available
        for (Order order : orders) {
            suggestionRepository.findFirstByOrderIdAndStatusOrderByCreatedAtDesc(order.getId(), SuggestionStatus.PENDING)
                    .ifPresent(suggestion -> {
                        logger.debug("[OrderService] Attaching pending ReassignmentSuggestion ID {} to Order {}", suggestion.getId(), order.getId());
                        order.setCurrentSuggestion(suggestion);
                    });
        }

        return orders;
    }

    @Transactional
    public ReassignmentSuggestion suggestReassignment(String orderId) {
        logger.info("[OrderService] On-demand reassignment suggestion requested for Order ID: '{}'", orderId);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> {
                    logger.error("[OrderService] Suggestion request failed: Order '{}' not found.", orderId);
                    return new IllegalArgumentException("Order not found: " + orderId);
                });

        if (order.getStatus() == OrderStatus.DELIVERED) {
            logger.error("[OrderService] Suggestion request failed: Order '{}' is already DELIVERED.", orderId);
            throw new IllegalStateException("Order is already DELIVERED and cannot be reassigned.");
        }

        logger.info("[OrderService] Invoking RoutingEngine facade with trigger reason: INITIAL");
        return routingEngine.generateAndPersistSuggestion(order, TriggerReason.INITIAL);
    }
}
