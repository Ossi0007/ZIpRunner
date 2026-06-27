package com.ziprun.service.event;

public class AgentOnlineEvent {
    private final String agentId;

    public AgentOnlineEvent(String agentId) {
        this.agentId = agentId;
    }

    public String getAgentId() {
        return agentId;
    }
}
