package com.eventalert.service;

import com.eventalert.notification.DeliveryCommand;
import com.eventalert.notification.NotificationAttemptResult;
import com.eventalert.notification.NotificationDispatcher;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class EventNotificationExecutionService {

    private final DeliveryCommandLoader deliveryCommandLoader;
    private final NotificationDispatcher notificationDispatcher;
    private final DeliveryOutcomeService deliveryOutcomeService;
    private final EventCompletionService eventCompletionService;

    public EventNotificationExecutionService(
            DeliveryCommandLoader deliveryCommandLoader,
            NotificationDispatcher notificationDispatcher,
            DeliveryOutcomeService deliveryOutcomeService,
            EventCompletionService eventCompletionService) {
        this.deliveryCommandLoader = deliveryCommandLoader;
        this.notificationDispatcher = notificationDispatcher;
        this.deliveryOutcomeService = deliveryOutcomeService;
        this.eventCompletionService = eventCompletionService;
    }

    public void executeForEvent(UUID eventId) {
        List<UUID> pendingDeliveryIds = deliveryCommandLoader.findPendingDeliveryIdsForEvent(eventId);
        for (UUID deliveryId : pendingDeliveryIds) {
            DeliveryCommand command = deliveryCommandLoader.load(deliveryId);
            Instant attemptedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
            NotificationAttemptResult result = notificationDispatcher.dispatch(command);
            deliveryOutcomeService.record(deliveryId, result, attemptedAt);
        }
        eventCompletionService.tryMarkCompleted(eventId);
    }
}