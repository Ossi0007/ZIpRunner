package com.ziprun.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "reassignment_suggestions")
public class ReassignmentSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id")
    private String orderId;

    @Column(name = "recommended_agent_id")
    private String recommendedAgentId;

    @Column(name = "recommended_agent_name")
    private String recommendedAgentName;

    @Column(name = "confidence_score")
    private Double confidenceScore;

    @Column(columnDefinition = "TEXT", length = 2048)
    private String reasoning;

    @Enumerated(EnumType.STRING)
    private SuggestionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_reason")
    private TriggerReason triggerReason;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public ReassignmentSuggestion() {}

    public ReassignmentSuggestion(String orderId, String recommendedAgentId, String recommendedAgentName,
                                  Double confidenceScore, String reasoning, SuggestionStatus status,
                                  TriggerReason triggerReason, LocalDateTime createdAt) {
        this.orderId = orderId;
        this.recommendedAgentId = recommendedAgentId;
        this.recommendedAgentName = recommendedAgentName;
        this.confidenceScore = confidenceScore;
        this.reasoning = reasoning;
        this.status = status;
        this.triggerReason = triggerReason;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getRecommendedAgentId() { return recommendedAgentId; }
    public void setRecommendedAgentId(String recommendedAgentId) { this.recommendedAgentId = recommendedAgentId; }

    public String getRecommendedAgentName() { return recommendedAgentName; }
    public void setRecommendedAgentName(String recommendedAgentName) { this.recommendedAgentName = recommendedAgentName; }

    public Double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Double confidenceScore) { this.confidenceScore = confidenceScore; }

    public String getReasoning() { return reasoning; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }

    public SuggestionStatus getStatus() { return status; }
    public void setStatus(SuggestionStatus status) { this.status = status; }

    public TriggerReason getTriggerReason() { return triggerReason; }
    public void setTriggerReason(TriggerReason triggerReason) { this.triggerReason = triggerReason; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
