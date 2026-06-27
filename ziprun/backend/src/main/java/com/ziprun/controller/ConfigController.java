package com.ziprun.controller;

import com.ziprun.config.RoutingConfig;
import com.ziprun.dto.StrategyUpdateRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/config")
public class ConfigController {

    private static final Logger logger = LoggerFactory.getLogger(ConfigController.class);

    private final RoutingConfig routingConfig;

    public ConfigController(RoutingConfig routingConfig) {
        this.routingConfig = routingConfig;
        logger.info("[ConfigController] Initialized successfully.");
    }

    @GetMapping("/strategy")
    public ResponseEntity<Map<String, String>> getActiveStrategy() {
        logger.debug("[ConfigController] Requested active routing strategy. Current: '{}'", routingConfig.getActiveStrategy());
        return ResponseEntity.ok(Map.of("strategy", routingConfig.getActiveStrategy()));
    }

    @PutMapping("/strategy")
    public ResponseEntity<Map<String, String>> updateActiveStrategy(@Valid @RequestBody StrategyUpdateRequest request) {
        logger.info("[ConfigController] ++++++++++++++++++++++++++++++++++++++++++++++++++++++++");
        logger.info("[ConfigController] RUNTIME CONFIG CHANGE REQUESTED: Switching active routing strategy from '{}' to '{}'", 
                routingConfig.getActiveStrategy(), request.getStrategy());
        
        routingConfig.setActiveStrategy(request.getStrategy());
        
        logger.info("[ConfigController] Strategy successfully toggled in memory to '{}'. All future HTTP and async requests will now utilize this strategy.", 
                routingConfig.getActiveStrategy());
        logger.info("[ConfigController] ++++++++++++++++++++++++++++++++++++++++++++++++++++++++");
        
        return ResponseEntity.ok(Map.of("strategy", routingConfig.getActiveStrategy(), "status", "success"));
    }
}
