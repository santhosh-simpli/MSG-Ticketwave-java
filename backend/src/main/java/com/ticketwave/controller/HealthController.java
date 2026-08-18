package com.ticketwave.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    @GetMapping("/")
    public Map<String, String> home() {
        return Map.of("application", "TicketWave", "status", "UP");
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("service", "ticketwave-backend", "status", "UP");
    }
}
