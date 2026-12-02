package com.eventalert.service;

import java.util.List;

public class EventIngestValidationException extends RuntimeException {

    private final List<String> details;

    public EventIngestValidationException(List<String> details) {
        super("Event ingest validation failed");
        this.details = List.copyOf(details);
    }

    public List<String> getDetails() {
        return details;
    }
}