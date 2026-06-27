package com.ziprun.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    private String id; // e.g., ORD-001

    private String description;

    @Column(name = "assigned_agent_id")
    private String assignedAgentId;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    // --- Sprint 2 Placeholder Fields ---
    @Column(nullable = true)
    private String zone;

    @Column(name = "weight_class", nullable = true)
    private String weightClass; // LIGHT, MEDIUM, HEAVY

    @Column(name = "sla_deadline", nullable = true)
    private LocalDateTime slaDeadline;

    @Column(name = "capacity_required", nullable = true)
    private Integer capacityRequired;

    @Transient
    private ReassignmentSuggestion currentSuggestion;

    public Order() {}

    public Order(String id, String description, String assignedAgentId, OrderStatus status, LocalDateTime createdAt) {
        this.id = id;
        this.description = description;
        this.assignedAgentId = assignedAgentId;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAssignedAgentId() { return assignedAgentId; }
    public void setAssignedAgentId(String assignedAgentId) { this.assignedAgentId = assignedAgentId; }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public String getWeightClass() { return weightClass; }
    public void setWeightClass(String weightClass) { this.weightClass = weightClass; }

    public LocalDateTime getSlaDeadline() { return slaDeadline; }
    public void setSlaDeadline(LocalDateTime slaDeadline) { this.slaDeadline = slaDeadline; }

    public Integer getCapacityRequired() { return capacityRequired; }
    public void setCapacityRequired(Integer capacityRequired) { this.capacityRequired = capacityRequired; }

    public ReassignmentSuggestion getCurrentSuggestion() { return currentSuggestion; }
    public void setCurrentSuggestion(ReassignmentSuggestion currentSuggestion) { this.currentSuggestion = currentSuggestion; }
}
