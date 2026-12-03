package com.eventalert.notification;

import com.eventalert.domain.DeliveryStatus;

public record NotificationAttemptResult(DeliveryStatus status, String sanitizedErrorMessage) {

    public NotificationAttemptResult {
        if (!isTerminalStatus(status)) {
            throw new IllegalArgumentException("Delivery outcome must be terminal: " + status);
        }
        if (status != DeliveryStatus.FAILED && sanitizedErrorMessage != null) {
            throw new IllegalArgumentException("Error description applies only to FAILED deliveries");
        }
        if (status == DeliveryStatus.FAILED && (sanitizedErrorMessage == null || sanitizedErrorMessage.isBlank())) {
            throw new IllegalArgumentException("FAILED delivery requires a controlled error description");
        }
    }

    public static NotificationAttemptResult failed(String description) {
        return new NotificationAttemptResult(DeliveryStatus.FAILED, description);
    }

    public static boolean isTerminalStatus(DeliveryStatus status) {
        return status == DeliveryStatus.SENT
                || status == DeliveryStatus.FAILED
                || status == DeliveryStatus.SIMULATED;
    }
}