package com.ziprun.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "agents")
public class Agent {

    @Id
    private String id; // e.g., AGT-001

    private String name;

    @Column(name = "active_order_count")
    private int activeOrderCount;

    @Enumerated(EnumType.STRING)
    private AgentStatus status;

    // --- Sprint 2 Placeholder Fields ---
    @Column(nullable = true)
    private String zone;

    @Column(name = "max_capacity", nullable = true)
    private Integer maxCapacity;

    public Agent() {}

    public Agent(String id, String name, int activeOrderCount, AgentStatus status) {
        this.id = id;
        this.name = name;
        this.activeOrderCount = activeOrderCount;
        this.status = status;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getActiveOrderCount() { return activeOrderCount; }
    public void setActiveOrderCount(int activeOrderCount) { this.activeOrderCount = activeOrderCount; }

    public AgentStatus getStatus() { return status; }
    public void setStatus(AgentStatus status) { this.status = status; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public Integer getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Integer maxCapacity) { this.maxCapacity = maxCapacity; }
}
