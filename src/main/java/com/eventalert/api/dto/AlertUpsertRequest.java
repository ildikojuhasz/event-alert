package com.eventalert.api.dto;

import com.eventalert.domain.EventType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AlertUpsertRequest {

    private String name;
    private Boolean enabled;
    private EventType eventType;
    private List<String> keywords = new ArrayList<>();
    private String criteriaSymbol;
    private Double minAbsChangePercent;
    private Double minMagnitude;
    private String emailTo;
    private Boolean slackEnabled;
    private Set<String> presentFields = new HashSet<>();
    private boolean keywordsPresent;

    public boolean isFieldPresent(String field) {
        return presentFields.contains(field);
    }

    public boolean isKeywordsPresent() {
        return keywordsPresent;
    }

    public void setKeywordsPresent(boolean keywordsPresent) {
        this.keywordsPresent = keywordsPresent;
    }

    public void setPresentFields(Set<String> presentFields) {
        this.presentFields = new HashSet<>(presentFields);
    }

    public Set<String> getPresentFields() {
        return Collections.unmodifiableSet(presentFields);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public EventType getEventType() {
        return eventType;
    }

    public void setEventType(EventType eventType) {
        this.eventType = eventType;
    }

    public List<String> getKeywords() {
        return keywords;
    }

    public void setKeywords(List<String> keywords) {
        this.keywords = keywords != null ? new ArrayList<>(keywords) : new ArrayList<>();
    }

    public String getCriteriaSymbol() {
        return criteriaSymbol;
    }

    public void setCriteriaSymbol(String criteriaSymbol) {
        this.criteriaSymbol = criteriaSymbol;
    }

    public Double getMinAbsChangePercent() {
        return minAbsChangePercent;
    }

    public void setMinAbsChangePercent(Double minAbsChangePercent) {
        this.minAbsChangePercent = minAbsChangePercent;
    }

    public Double getMinMagnitude() {
        return minMagnitude;
    }

    public void setMinMagnitude(Double minMagnitude) {
        this.minMagnitude = minMagnitude;
    }

    public String getEmailTo() {
        return emailTo;
    }

    public void setEmailTo(String emailTo) {
        this.emailTo = emailTo;
    }

    public Boolean getSlackEnabled() {
        return slackEnabled;
    }

    public void setSlackEnabled(Boolean slackEnabled) {
        this.slackEnabled = slackEnabled;
    }
}