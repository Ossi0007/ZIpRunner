package com.ziprun.dto;

import com.ziprun.domain.SuggestionStatus;
import jakarta.validation.constraints.NotNull;

public class SuggestionUpdateRequest {

    @NotNull
    private SuggestionStatus status;

    public SuggestionStatus getStatus() { return status; }
    public void setStatus(SuggestionStatus status) { this.status = status; }
}
