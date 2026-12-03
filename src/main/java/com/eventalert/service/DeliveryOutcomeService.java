package com.eventalert.service;

import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.notification.NotificationAttemptResult;
import com.eventalert.repository.DeliveryRecordRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryOutcomeService {

    private final DeliveryRecordRepository deliveryRecordRepository;

    public DeliveryOutcomeService(DeliveryRecordRepository deliveryRecordRepository) {
        this.deliveryRecordRepository = deliveryRecordRepository;
    }

    @Transactional
    public void record(UUID deliveryId, NotificationAttemptResult result, Instant attemptedAt) {
        DeliveryRecord delivery = deliveryRecordRepository.findById(deliveryId).orElseThrow();
        if (delivery.getStatus() != DeliveryStatus.PENDING) {
            throw new NotificationExecutionException("Delivery outcome already recorded");
        }
        if (!NotificationAttemptResult.isTerminalStatus(result.status())) {
            throw new NotificationExecutionException("Delivery outcome must be terminal");
        }
        delivery.setStatus(result.status());
        delivery.setAttemptedAt(attemptedAt);
        delivery.setErrorMessage(result.status() == DeliveryStatus.FAILED ? result.sanitizedErrorMessage() : null);
        deliveryRecordRepository.save(delivery);
    }
}