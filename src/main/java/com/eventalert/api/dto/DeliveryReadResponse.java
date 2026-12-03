package com.eventalert.api.dto;

import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class DeliveryReadResponse {

    private final UUID id;
    private final UUID eventId;
    private final UUID alertId;
    private final String alertName;
    private final DeliveryChannel channel;
    private final String emailRecipient;
    private final DeliveryStatus status;
    private final Instant attemptedAt;
    private final String errorMessage;

    public DeliveryReadResponse(
            UUID id,
            UUID eventId,
            UUID alertId,
            String alertName,
            DeliveryChannel channel,
            String emailRecipient,
            DeliveryStatus status,
            Instant attemptedAt,
            String errorMessage) {
        this.id = id;
        this.eventId = eventId;
        this.alertId = alertId;
        this.alertName = alertName;
        this.channel = channel;
        this.emailRecipient = emailRecipient;
        this.status = status;
        this.attemptedAt = attemptedAt;
        this.errorMessage = errorMessage;
    }

    public static DeliveryReadResponse from(DeliveryRecord delivery) {
        return new DeliveryReadResponse(
                delivery.getId(),
                delivery.getEvent().getId(),
                delivery.getAlertId(),
                delivery.getAlertName(),
                delivery.getChannel(),
                delivery.getEmailRecipient(),
                delivery.getStatus(),
                delivery.getAttemptedAt(),
                delivery.getErrorMessage());
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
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

    public String getEmailRecipient() {
        return emailRecipient;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}