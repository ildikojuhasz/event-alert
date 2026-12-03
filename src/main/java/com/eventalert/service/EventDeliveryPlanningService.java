package com.eventalert.service;

import com.eventalert.domain.Alert;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventDeliveryPlanningService {

    private final EventRecordRepository eventRecordRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final AlertMatchingService alertMatchingService;

    public EventDeliveryPlanningService(
            EventRecordRepository eventRecordRepository,
            DeliveryRecordRepository deliveryRecordRepository,
            AlertMatchingService alertMatchingService) {
        this.eventRecordRepository = eventRecordRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.alertMatchingService = alertMatchingService;
    }

    @Transactional
    public void planDeliveries(UUID eventId) {
        EventRecord event =
                eventRecordRepository
                        .findById(eventId)
                        .orElseThrow(() -> new IllegalStateException("Event not found: " + eventId));
        if (event.getProcessingStatus() != ProcessingStatus.PROCESSING) {
            return;
        }

        List<Alert> matchingAlerts = alertMatchingService.findMatchingAlerts(event);
        if (matchingAlerts.isEmpty()) {
            event.setProcessingStatus(ProcessingStatus.COMPLETED);
            eventRecordRepository.save(event);
            return;
        }

        for (Alert alert : matchingAlerts) {
            if (hasEmailChannel(alert)) {
                deliveryRecordRepository.save(
                        new DeliveryRecord(
                                event,
                                alert,
                                DeliveryChannel.EMAIL,
                                DeliveryStatus.PENDING,
                                alert.getEmailTo().trim()));
            }
            if (alert.isSlackEnabled()) {
                deliveryRecordRepository.save(
                        new DeliveryRecord(event, alert, DeliveryChannel.SLACK, DeliveryStatus.PENDING, null));
            }
        }
    }

    private static boolean hasEmailChannel(Alert alert) {
        return alert.getEmailTo() != null && !alert.getEmailTo().isBlank();
    }
}