package com.ziprun.service;

import com.ziprun.domain.Agent;
import com.ziprun.domain.AgentStatus;
import com.ziprun.dto.AgentStatusUpdateRequest;
import com.ziprun.repository.AgentRepository;
import com.ziprun.service.event.AgentOfflineEvent;
import com.ziprun.service.event.AgentOnlineEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AgentService {

    private static final Logger logger = LoggerFactory.getLogger(AgentService.class);

    private final AgentRepository agentRepository;
    private final ApplicationEventPublisher eventPublisher;

    public AgentService(AgentRepository agentRepository, ApplicationEventPublisher eventPublisher) {
        this.agentRepository = agentRepository;
        this.eventPublisher = eventPublisher;
        logger.info("[AgentService] Initialized successfully.");
    }

    @Transactional(readOnly = true)
    public List<Agent> getAllAgents() {
        logger.debug("[AgentService] Fetching all agents from repository...");
        return agentRepository.findAll();
    }

    @Transactional
    public Agent updateAgentStatus(String id, AgentStatusUpdateRequest request) {
        logger.info("[AgentService] --------------------------------------------------------");
        logger.info("[AgentService] Received status update request for Agent ID: '{}' -> New Status: '{}'", id, request.getStatus());

        Agent agent = agentRepository.findById(id)
                .orElseThrow(() -> {
                    logger.error("[AgentService] Update failed: Agent ID '{}' not found in database.", id);
                    return new IllegalArgumentException("Agent not found: " + id);
                });

        AgentStatus oldStatus = agent.getStatus();
        AgentStatus newStatus = request.getStatus();
        agent.setStatus(newStatus);
        Agent savedAgent = agentRepository.save(agent);

        logger.info("[AgentService] Successfully persisted Agent '{}' status transition: {} -> {}", id, oldStatus, newStatus);

        // Trigger Agentic Re-planning Loop if agent transitions to OFFLINE
        if (newStatus == AgentStatus.OFFLINE && oldStatus != AgentStatus.OFFLINE) {
            logger.info("[AgentService] ALERT: Agent '{}' transitioned to OFFLINE! Publishing in-memory AgentOfflineEvent...", id);
            eventPublisher.publishEvent(new AgentOfflineEvent(id));
            logger.info("[AgentService] Event published successfully. Returning synchronous HTTP response immediately (Re-planning runs @Async).");
        }

        // Trigger Reactive Self-Healing Loop if agent transitions to AVAILABLE
        if (newStatus == AgentStatus.AVAILABLE && oldStatus != AgentStatus.AVAILABLE) {
            logger.info("[AgentService] ALERT: Agent '{}' transitioned to AVAILABLE! Publishing in-memory AgentOnlineEvent to heal blocked suggestions...", id);
            eventPublisher.publishEvent(new AgentOnlineEvent(id));
            logger.info("[AgentService] Event published successfully. Returning synchronous HTTP response immediately (Self-healing runs @Async).");
        }

        logger.info("[AgentService] --------------------------------------------------------");
        return savedAgent;
    }
}
