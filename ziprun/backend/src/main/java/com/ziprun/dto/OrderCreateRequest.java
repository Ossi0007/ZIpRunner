package com.ziprun.dto;

import jakarta.validation.constraints.NotBlank;

public class OrderCreateRequest {

    @NotBlank
    private String id;

    @NotBlank
    private String description;

    @NotBlank
    private String assignedAgentId;

    private String zone;
    private String weightClass;
    private Integer capacityRequired;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAssignedAgentId() { return assignedAgentId; }
    public void setAssignedAgentId(String assignedAgentId) { this.assignedAgentId = assignedAgentId; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public String getWeightClass() { return weightClass; }
    public void setWeightClass(String weightClass) { this.weightClass = weightClass; }

    public Integer getCapacityRequired() { return capacityRequired; }
    public void setCapacityRequired(Integer capacityRequired) { this.capacityRequired = capacityRequired; }
}
