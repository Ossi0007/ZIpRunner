package com.ziprun.controller;

import com.ziprun.domain.ReassignmentSuggestion;
import com.ziprun.dto.SuggestionUpdateRequest;
import com.ziprun.service.ReassignmentService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/suggestions")
public class SuggestionController {

    private static final Logger logger = LoggerFactory.getLogger(SuggestionController.class);

    private final ReassignmentService reassignmentService;

    public SuggestionController(ReassignmentService reassignmentService) {
        this.reassignmentService = reassignmentService;
    }

    @GetMapping
    public ResponseEntity<List<ReassignmentSuggestion>> getSuggestions(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(reassignmentService.getSuggestions(status));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ReassignmentSuggestion> updateSuggestionStatus(@PathVariable Long id, @Valid @RequestBody SuggestionUpdateRequest request) {
        return ResponseEntity.ok(reassignmentService.updateSuggestionStatus(id, request));
    }

    // Clean Exception Handler to return explicit JSON error messages to the React frontend on validation failure
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleIllegalStateException(IllegalStateException ex) {
        logger.error("[SuggestionController] Error processing request: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
    }
}
