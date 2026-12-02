package com.eventalert.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private boolean enabled;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private EventType eventType;

    @Column(name = "criteria_symbol", length = 64)
    private String criteriaSymbol;

    @Column(name = "min_abs_change_percent")
    private Double minAbsChangePercent;

    @Column(name = "min_magnitude")
    private Double minMagnitude;

    @ElementCollection
    @CollectionTable(name = "alert_keywords", joinColumns = @JoinColumn(name = "alert_id"))
    @OrderColumn(name = "keyword_order")
    @Column(name = "keyword", nullable = false, length = 255)
    private List<String> keywords = new ArrayList<>();

    @Column(name = "email_to", length = 320)
    private String emailTo;

    @Column(name = "slack_enabled", nullable = false)
    private boolean slackEnabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Alert() {
    }

    public Alert(String name, EventType eventType, boolean enabled) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.eventType = eventType;
        this.enabled = enabled;
    }

    @PrePersist
    void onCreate() {
        Instant now = dbNow();
        createdAt = now;
        updatedAt = now;
    }

    public void markUpdated() {
        updatedAt = dbNow();
    }

    private static Instant dbNow() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public EventType getEventType() {
        return eventType;
    }

    public void setEventType(EventType eventType) {
        this.eventType = eventType;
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

    public List<String> getKeywords() {
        return keywords;
    }

    public void setKeywords(List<String> keywords) {
        this.keywords = keywords != null ? new ArrayList<>(keywords) : new ArrayList<>();
    }

    public String getEmailTo() {
        return emailTo;
    }

    public void setEmailTo(String emailTo) {
        this.emailTo = emailTo;
    }

    public boolean isSlackEnabled() {
        return slackEnabled;
    }

    public void setSlackEnabled(boolean slackEnabled) {
        this.slackEnabled = slackEnabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}