package com.eventalert.service;

import java.util.List;

public class AlertValidationException extends RuntimeException {

    private final List<String> details;

    public AlertValidationException(List<String> details) {
        super("Alert validation failed");
        this.details = List.copyOf(details);
    }

    public List<String> getDetails() {
        return details;
    }
}