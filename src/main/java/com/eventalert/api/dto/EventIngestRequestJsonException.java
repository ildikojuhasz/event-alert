package com.eventalert.api.dto;

import java.util.List;

public class EventIngestRequestJsonException extends RuntimeException {

    private final List<String> details;

    public EventIngestRequestJsonException(String message, List<String> details) {
        super(message);
        this.details = List.copyOf(details);
    }

    public List<String> getDetails() {
        return details;
    }
}