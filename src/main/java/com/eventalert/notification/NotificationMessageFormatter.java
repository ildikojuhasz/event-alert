package com.eventalert.notification;

import com.eventalert.domain.EventType;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public final class NotificationMessageFormatter {

    private static final DateTimeFormatter OCCURRED_AT =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneOffset.UTC);

    private NotificationMessageFormatter() {}

    public static String emailSubject(String alertName) {
        return sanitizeSingleLine("Event alert: " + alertName);
    }

    public static String emailBody(DeliveryCommand command) {
        return formatBody(command);
    }

    public static String slackPlainText(DeliveryCommand command) {
        return formatBody(command);
    }

    private static String formatBody(DeliveryCommand command) {
        StringBuilder body = new StringBuilder();
        body.append("Alert: ").append(command.alertName()).append('\n');
        body.append("Event type: ").append(command.eventType()).append('\n');
        body.append("Title: ").append(command.eventTitle()).append('\n');
        body.append("Occurred at: ").append(formatInstant(command.eventOccurredAt())).append('\n');
        body.append("Source: ").append(command.eventSource()).append('\n');
        if (command.eventSummary() != null && !command.eventSummary().isBlank()) {
            body.append("Summary: ").append(command.eventSummary()).append('\n');
        }
        if (command.eventType() == EventType.MARKET_MOVEMENT) {
            if (command.symbol() != null) {
                body.append("Symbol: ").append(command.symbol()).append('\n');
            }
            if (command.changePercent() != null) {
                body.append("Change %: ").append(command.changePercent()).append('\n');
            }
        }
        if (command.eventType() == EventType.EARTHQUAKE && command.magnitude() != null) {
            body.append("Magnitude: ").append(command.magnitude()).append('\n');
        }
        return body.toString();
    }

    static String sanitizeSingleLine(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String formatInstant(Instant instant) {
        return OCCURRED_AT.format(instant);
    }
}