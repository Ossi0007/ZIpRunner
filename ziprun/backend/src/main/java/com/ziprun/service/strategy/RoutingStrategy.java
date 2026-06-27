package com.ziprun.service.strategy;

import com.ziprun.domain.Agent;
import com.ziprun.domain.Order;
import com.ziprun.domain.ReassignmentSuggestion;
import com.ziprun.domain.TriggerReason;

import java.util.List;

public interface RoutingStrategy {
    String getStrategyName();
    ReassignmentSuggestion generateSuggestion(Order order, List<Agent> availableAgents, TriggerReason triggerReason);
}
