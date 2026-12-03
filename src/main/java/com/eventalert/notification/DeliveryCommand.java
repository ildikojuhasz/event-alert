package com.eventalert.notification;

import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.EventType;
import java.time.Instant;
import java.util.UUID;

public record DeliveryCommand(
        UUID deliveryId,
        DeliveryChannel channel,
        String alertName,
        String emailRecipient,
        EventType eventType,
        String eventSource,
        Instant eventOccurredAt,
        String eventTitle,
        String eventSummary,
        String symbol,
        Double changePercent,
        Double magnitude) {}