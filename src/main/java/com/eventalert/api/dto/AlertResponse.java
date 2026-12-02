package com.eventalert.api.dto;

import com.eventalert.domain.Alert;
import com.eventalert.domain.EventType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Response-only DTO: type-specific criteria fields are omitted when incompatible with {@link #eventType}
 * (unlike requests, which accept a superset parsed from JSON).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AlertResponse {

    private final UUID id;
    private final String name;
    private final boolean enabled;
    private final EventType eventType;
    private final List<String> keywords;
    private final String criteriaSymbol;
    private final Double minAbsChangePercent;
    private final Double minMagnitude;
    private final String emailTo;
    private final boolean slackEnabled;
    private final Instant createdAt;
    private final Instant updatedAt;

    private AlertResponse(
            UUID id,
            String name,
            boolean enabled,
            EventType eventType,
            List<String> keywords,
            String criteriaSymbol,
            Double minAbsChangePercent,
            Double minMagnitude,
            String emailTo,
            boolean slackEnabled,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.name = name;
        this.enabled = enabled;
        this.eventType = eventType;
        this.keywords = keywords;
        this.criteriaSymbol = criteriaSymbol;
        this.minAbsChangePercent = minAbsChangePercent;
        this.minMagnitude = minMagnitude;
        this.emailTo = emailTo;
        this.slackEnabled = slackEnabled;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static AlertResponse from(Alert alert) {
        alert.getKeywords().size();
        List<String> keywords = null;
        String criteriaSymbol = null;
        Double minAbsChangePercent = null;
        Double minMagnitude = null;

        switch (alert.getEventType()) {
            case BREAKING_NEWS -> keywords = List.copyOf(alert.getKeywords());
            case MARKET_MOVEMENT -> {
                criteriaSymbol = alert.getCriteriaSymbol();
                minAbsChangePercent = alert.getMinAbsChangePercent();
            }
            case EARTHQUAKE -> minMagnitude = alert.getMinMagnitude();
        }

        return new AlertResponse(
                alert.getId(),
                alert.getName(),
                alert.isEnabled(),
                alert.getEventType(),
                keywords,
                criteriaSymbol,
                minAbsChangePercent,
                minMagnitude,
                alert.getEmailTo(),
                alert.isSlackEnabled(),
                alert.getCreatedAt(),
                alert.getUpdatedAt());
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public EventType getEventType() {
        return eventType;
    }

    public List<String> getKeywords() {
        return keywords;
    }

    public String getCriteriaSymbol() {
        return criteriaSymbol;
    }

    public Double getMinAbsChangePercent() {
        return minAbsChangePercent;
    }

    public Double getMinMagnitude() {
        return minMagnitude;
    }

    public String getEmailTo() {
        return emailTo;
    }

    public boolean isSlackEnabled() {
        return slackEnabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}