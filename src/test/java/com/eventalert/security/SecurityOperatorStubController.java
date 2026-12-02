package com.eventalert.security;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Stand-in operator routes not implemented yet (security tests only). */
@RestController
class SecurityOperatorStubController {

    @GetMapping("/api/events")
    ResponseEntity<String> listEvents() {
        return ResponseEntity.ok("events");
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