package com.ziprun.dto;

public class AIResponseDto {

    private String recommendedAgentId;
    private Double confidenceScore;
    private String reasoning;

    public AIResponseDto() {}

    public AIResponseDto(String recommendedAgentId, Double confidenceScore, String reasoning) {
        this.recommendedAgentId = recommendedAgentId;
        this.confidenceScore = confidenceScore;
        this.reasoning = reasoning;
    }

    public String getRecommendedAgentId() { return recommendedAgentId; }
    public void setRecommendedAgentId(String recommendedAgentId) { this.recommendedAgentId = recommendedAgentId; }

    public Double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Double confidenceScore) { this.confidenceScore = confidenceScore; }

    public String getReasoning() { return reasoning; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }
}
