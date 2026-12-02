package com.eventalert.api.dto;

import java.util.UUID;

public class EventIngestResponse {

    private final UUID id;

    public EventIngestResponse(UUID id) {
        this.id = id;
    }

    public UUID getId() {
        return id;
    }
}