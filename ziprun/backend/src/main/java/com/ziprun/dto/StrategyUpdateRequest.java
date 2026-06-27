package com.ziprun.dto;

import jakarta.validation.constraints.NotBlank;

public class StrategyUpdateRequest {

    @NotBlank
    private String strategy; // RULE_BASED or AI

    public String getStrategy() { return strategy; }
    public void setStrategy(String strategy) { this.strategy = strategy; }
}
