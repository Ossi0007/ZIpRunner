package com.ziprun.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class RoutingConfig {

    @Value("${ziprun.routing.default-strategy:RULE_BASED}")
    private String defaultStrategy;

    private final AtomicReference<String> activeStrategy = new AtomicReference<>();

    @PostConstruct
    public void init() {
        activeStrategy.set(defaultStrategy);
    }

    public String getActiveStrategy() {
        return activeStrategy.get();
    }

    public void setActiveStrategy(String strategy) {
        if (!"RULE_BASED".equalsIgnoreCase(strategy) && !"AI".equalsIgnoreCase(strategy)) {
            throw new IllegalArgumentException("Invalid strategy: " + strategy + ". Supported: RULE_BASED, AI");
        }
        activeStrategy.set(strategy.toUpperCase());
    }
}
