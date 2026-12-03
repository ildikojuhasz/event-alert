package com.eventalert.service;

import com.eventalert.config.AppProcessingProperties;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class EventProcessingOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(EventProcessingOrchestrator.class);

    private final AppProcessingProperties processingProperties;
    private final EventClaimService eventClaimService;
    private final EventDeliveryPlanningService deliveryPlanningService;
    private final EventNotificationExecutionService notificationExecutionService;
    private final EventProcessingFailureService failureService;

    public EventProcessingOrchestrator(
            AppProcessingProperties processingProperties,
            EventClaimService eventClaimService,
            EventDeliveryPlanningService deliveryPlanningService,
            EventNotificationExecutionService notificationExecutionService,
            EventProcessingFailureService failureService) {
        this.processingProperties = processingProperties;
        this.eventClaimService = eventClaimService;
        this.deliveryPlanningService = deliveryPlanningService;
        this.notificationExecutionService = notificationExecutionService;
        this.failureService = failureService;
    }

    public int processNextBatch() {
        int limit = processingProperties.getMaxEventsPerPoll();
        int processed = 0;
        for (int i = 0; i < limit; i++) {
            if (!processOne()) {
                break;
            }
            processed++;
        }
        return processed;
    }

    public boolean processOne() {
        UUID eventId = null;
        try {
            Optional<UUID> claimed = eventClaimService.claimNextPendingEvent();
            if (claimed.isEmpty()) {
                return false;
            }
            eventId = claimed.get();
            deliveryPlanningService.planDeliveries(eventId);
            try {
                notificationExecutionService.executeForEvent(eventId);
            } catch (NotificationExecutionException ex) {
                log.warn("Notification execution failed for event {}", eventId);
                failureService.markFailed(eventId);
            }
            return true;
        } catch (Exception ex) {
            if (eventId != null) {
                log.warn("Processing failed for event {}", eventId);
                try {
                    failureService.markFailed(eventId);
                } catch (Exception persistEx) {
                    log.error(
                            "Could not persist FAILED status for event {}. "
                                    + "FAILED persistence is not guaranteed during database unavailability.",
                            eventId);
                }
            } else {
                log.warn("Processing failed before an event was claimed");
            }
            return eventId != null;
        }
    }
}