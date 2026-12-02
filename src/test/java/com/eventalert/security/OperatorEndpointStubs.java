package com.eventalert.security;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only stand-ins for operator routes not covered by a given test slice. Loaded via
 * {@code @Import} on {@link SecurityIntegrationTest} only.
 */
@TestConfiguration
public class OperatorEndpointStubs {

    @Bean
    SecurityOperatorStubController securityOperatorStubController() {
        return new SecurityOperatorStubController();
    }

    @RestController
    static class SecurityOperatorStubController {

        @GetMapping("/api/events")
        ResponseEntity<String> listEvents() {
            return ResponseEntity.ok("events");
        }

        @GetMapping("/api/alerts")
        ResponseEntity<String> listAlerts() {
            return ResponseEntity.ok("alerts");
        }

        @PostMapping("/api/alerts")
        ResponseEntity<String> createAlert() {
            return ResponseEntity.ok("created");
        }

        @GetMapping("/api/alerts/{id}")
        ResponseEntity<String> getAlert(@PathVariable String id) {
            return ResponseEntity.ok(id);
        }

        @PutMapping("/api/alerts/{id}")
        ResponseEntity<String> updateAlert(@PathVariable String id) {
            return ResponseEntity.ok(id);
        }

        @DeleteMapping("/api/alerts/{id}")
        ResponseEntity<String> deleteAlert(@PathVariable String id) {
            return ResponseEntity.ok(id);
        }

        @GetMapping("/api/deliveries")
        ResponseEntity<String> listDeliveries() {
            return ResponseEntity.ok("deliveries");
        }

        @GetMapping("/admin")
        ResponseEntity<String> admin() {
            return ResponseEntity.ok("admin");
        }
    }
}