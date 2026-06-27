package com.ziprun.service.event;

public class AgentOfflineEvent {
    private final String agentId;

    public AgentOfflineEvent(String agentId) {
        this.agentId = agentId;
    }

    public String getAgentId() {
        return agentId;
    }
}
