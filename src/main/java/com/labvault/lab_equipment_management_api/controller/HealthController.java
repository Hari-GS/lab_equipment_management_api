package com.labvault.lab_equipment_management_api.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {
    @GetMapping
    public Map<String, String> status() {
        return Map.of("status", "UP", "timestamp", Instant.now().toString());
    }

    @GetMapping("/ready")
    public Map<String, Boolean> isReady() {
        return Map.of("ready", true);
    }
}
