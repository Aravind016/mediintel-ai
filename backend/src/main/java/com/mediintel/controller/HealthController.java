package com.mediintel.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("service", "mediintel-backend");
        response.put("status", "UP");
        response.put("timestamp", Instant.now().toString());
        try {
            Integer dbCheck = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            response.put("database", dbCheck != null && dbCheck == 1 ? "CONNECTED" : "UNKNOWN");
        } catch (Exception ex) {
            response.put("database", "DISCONNECTED");
        }
        return ResponseEntity.ok(response);
    }
}
