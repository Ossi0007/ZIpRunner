package com.ziprun.controller;

import com.ziprun.domain.Agent;
import com.ziprun.dto.AgentStatusUpdateRequest;
import com.ziprun.service.AgentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @GetMapping
    public ResponseEntity<List<Agent>> getAllAgents() {
        return ResponseEntity.ok(agentService.getAllAgents());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Agent> updateAgentStatus(@PathVariable String id, @Valid @RequestBody AgentStatusUpdateRequest request) {
        return ResponseEntity.ok(agentService.updateAgentStatus(id, request));
    }
}
