package com.eventalert.service;

import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventRecord;
import com.eventalert.notification.DeliveryCommand;
import com.eventalert.repository.DeliveryRecordRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryCommandLoader {

    private final DeliveryRecordRepository deliveryRecordRepository;

    public DeliveryCommandLoader(DeliveryRecordRepository deliveryRecordRepository) {
        this.deliveryRecordRepository = deliveryRecordRepository;
    }

    @Transactional(readOnly = true)
    public List<UUID> findPendingDeliveryIdsForEvent(UUID eventId) {
        return deliveryRecordRepository.findByEvent_IdAndStatus(eventId, DeliveryStatus.PENDING).stream()
                .map(DeliveryRecord::getId)
                .toList();
    }

    @Transactional(readOnly = true)
    public DeliveryCommand load(UUID deliveryId) {
        DeliveryRecord delivery = deliveryRecordRepository.findById(deliveryId).orElseThrow();
        EventRecord event = delivery.getEvent();
        return new DeliveryCommand(
                delivery.getId(),
                delivery.getChannel(),
                delivery.getAlertName(),
                delivery.getEmailRecipient(),
                event.getEventType(),
                event.getSource(),
                event.getOccurredAt(),
                event.getTitle(),
                event.getSummary(),
                event.getSymbol(),
                event.getChangePercent(),
                event.getMagnitude());
    }
}