package com.eventalert.api;

import com.eventalert.api.dto.EventIngestRequest;
import com.eventalert.api.dto.EventIngestRequestParser;
import com.eventalert.api.dto.EventIngestResponse;
import com.eventalert.service.EventIngestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/events")
public class EventIngestController {

    private final EventIngestService eventIngestService;

    public EventIngestController(EventIngestService eventIngestService) {
        this.eventIngestService = eventIngestService;
    }

    @PostMapping
    public ResponseEntity<EventIngestResponse> ingest(@RequestBody JsonNode body) {
        EventIngestRequest request = EventIngestRequestParser.parse(body);
        EventIngestResponse response = eventIngestService.ingest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}