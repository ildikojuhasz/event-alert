package com.eventalert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_records")
public class DeliveryRecord {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private EventRecord event;

    @Column(name = "alert_id", nullable = false, updatable = false)
    private UUID alertId;

    @Column(name = "alert_name", nullable = false, updatable = false, length = 255)
    private String alertName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeliveryChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeliveryStatus status;

    @Column(name = "attempted_at")
    private Instant attemptedAt;

    @Column(name = "error_message", length = 1024)
    private String errorMessage;

    @Column(name = "email_recipient", length = 320, updatable = false)
    private String emailRecipient;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DeliveryRecord() {
    }

    public DeliveryRecord(
            EventRecord event, Alert alert, DeliveryChannel channel, DeliveryStatus status, String emailRecipient) {
        this.id = UUID.randomUUID();
        this.event = event;
        this.alertId = alert.getId();
        this.alertName = alert.getName();
        this.channel = channel;
        this.status = status;
        this.emailRecipient = emailRecipient;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public EventRecord getEvent() {
        return event;
    }

    public UUID getAlertId() {
        return alertId;
    }

    public String getAlertName() {
        return alertName;
    }

    public DeliveryChannel getChannel() {
        return channel;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStatus status) {
        this.status = status;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }

    public void setAttemptedAt(Instant attemptedAt) {
        this.attemptedAt = attemptedAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getEmailRecipient() {
        return emailRecipient;
    }
}