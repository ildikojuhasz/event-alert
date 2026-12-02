package com.eventalert.api;

import com.eventalert.api.dto.AlertRequestParser;
import com.eventalert.api.dto.AlertResponse;
import com.eventalert.api.dto.AlertUpsertRequest;
import com.eventalert.service.AlertService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @PostMapping
    public ResponseEntity<AlertResponse> create(@RequestBody JsonNode body) {
        AlertUpsertRequest request = AlertRequestParser.parse(body);
        AlertResponse response = alertService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public List<AlertResponse> list() {
        return alertService.list();
    }

    @GetMapping("/{id}")
    public AlertResponse get(@PathVariable String id) {
        return alertService.get(AlertIdParser.parseCanonical(id));
    }

    @PutMapping("/{id}")
    public AlertResponse replace(@PathVariable String id, @RequestBody JsonNode body) {
        AlertUpsertRequest request = AlertRequestParser.parse(body);
        return alertService.replace(AlertIdParser.parseCanonical(id), request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        alertService.delete(AlertIdParser.parseCanonical(id));
        return ResponseEntity.noContent().build();
    }
}