package com.ziprun.dto;

import com.ziprun.domain.AgentStatus;
import jakarta.validation.constraints.NotNull;

public class AgentStatusUpdateRequest {

    @NotNull
    private AgentStatus status;

    public AgentStatus getStatus() { return status; }
    public void setStatus(AgentStatus status) { this.status = status; }
}
