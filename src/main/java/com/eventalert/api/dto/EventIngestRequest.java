package com.eventalert.api.dto;

import com.eventalert.domain.EventType;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class EventIngestRequest {

    private String source;
    private String externalId;
    private EventType eventType;
    private String occurredAt;
    private String title;
    private String summary;
    private String symbol;
    private Double changePercent;
    private Double magnitude;
    private Set<String> presentFields = new HashSet<>();

    public boolean isFieldPresent(String field) {
        return presentFields.contains(field);
    }

    public Set<String> getPresentFields() {
        return Collections.unmodifiableSet(presentFields);
    }

    public void setPresentFields(Set<String> presentFields) {
        this.presentFields = new HashSet<>(presentFields);
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getExternalId() {
        return externalId;
    }

    public void setExternalId(String externalId) {
        this.externalId = externalId;
    }

    public EventType getEventType() {
        return eventType;
    }

    public void setEventType(EventType eventType) {
        this.eventType = eventType;
    }

    public String getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(String occurredAt) {
        this.occurredAt = occurredAt;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public Double getChangePercent() {
        return changePercent;
    }

    public void setChangePercent(Double changePercent) {
        this.changePercent = changePercent;
    }

    public Double getMagnitude() {
        return magnitude;
    }

    public void setMagnitude(Double magnitude) {
        this.magnitude = magnitude;
    }
}