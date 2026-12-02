package com.eventalert.testsupport;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Active only in the {@code test} profile to verify operator authorization rules without implementing full APIs.
 */
@RestController
@Profile("test")
public class OperatorEndpointStubs {

    @GetMapping("/api/events")
    public ResponseEntity<String> listEvents() {
        return ResponseEntity.ok("events");
    }

    @GetMapping("/api/alerts")
    public ResponseEntity<String> listAlerts() {
        return ResponseEntity.ok("alerts");
    }

    @PostMapping("/api/alerts")
    public ResponseEntity<String> createAlert() {
        return ResponseEntity.ok("created");
    }

    @GetMapping("/api/alerts/{id}")
    public ResponseEntity<String> getAlert(@PathVariable String id) {
        return ResponseEntity.ok(id);
    }

    @PutMapping("/api/alerts/{id}")
    public ResponseEntity<String> updateAlert(@PathVariable String id) {
        return ResponseEntity.ok(id);
    }

    @DeleteMapping("/api/alerts/{id}")
    public ResponseEntity<String> deleteAlert(@PathVariable String id) {
        return ResponseEntity.ok(id);
    }

    @GetMapping("/api/deliveries")
    public ResponseEntity<String> listDeliveries() {
        return ResponseEntity.ok("deliveries");
    }

    @GetMapping("/admin")
    public ResponseEntity<String> admin() {
        return ResponseEntity.ok("admin");
    }
}