package com.eventalert.api.dto;

import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class EventReadResponse {

    private final UUID id;
    private final String source;
    private final String externalId;
    private final EventType eventType;
    private final String title;
    private final String summary;
    private final Instant occurredAt;
    private final String symbol;
    private final Double changePercent;
    private final Double magnitude;
    private final ProcessingStatus processingStatus;

    public EventReadResponse(
            UUID id,
            String source,
            String externalId,
            EventType eventType,
            String title,
            String summary,
            Instant occurredAt,
            String symbol,
            Double changePercent,
            Double magnitude,
            ProcessingStatus processingStatus) {
        this.id = id;
        this.source = source;
        this.externalId = externalId;
        this.eventType = eventType;
        this.title = title;
        this.summary = summary;
        this.occurredAt = occurredAt;
        this.symbol = symbol;
        this.changePercent = changePercent;
        this.magnitude = magnitude;
        this.processingStatus = processingStatus;
    }

    public static EventReadResponse from(EventRecord event) {
        String summary = event.getSummary();
        String symbol = event.getSymbol();
        Double changePercent = event.getChangePercent();
        Double magnitude = event.getMagnitude();

        switch (event.getEventType()) {
            case BREAKING_NEWS -> {
                symbol = null;
                changePercent = null;
                magnitude = null;
            }
            case MARKET_MOVEMENT -> magnitude = null;
            case EARTHQUAKE -> {
                symbol = null;
                changePercent = null;
            }
        }

        return new EventReadResponse(
                event.getId(),
                event.getSource(),
                event.getExternalId(),
                event.getEventType(),
                event.getTitle(),
                summary,
                event.getOccurredAt(),
                symbol,
                changePercent,
                magnitude,
                event.getProcessingStatus());
    }

    public UUID getId() {
        return id;
    }

    public String getSource() {
        return source;
    }

    public String getExternalId() {
        return externalId;
    }

    public EventType getEventType() {
        return eventType;
    }

    public String getTitle() {
        return title;
    }

    public String getSummary() {
        return summary;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getSymbol() {
        return symbol;
    }

    public Double getChangePercent() {
        return changePercent;
    }

    public Double getMagnitude() {
        return magnitude;
    }

    public ProcessingStatus getProcessingStatus() {
        return processingStatus;
    }
}