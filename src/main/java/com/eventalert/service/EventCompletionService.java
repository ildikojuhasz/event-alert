package com.eventalert.service;

import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventCompletionService {

    private final EventRecordRepository eventRecordRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;

    public EventCompletionService(
            EventRecordRepository eventRecordRepository, DeliveryRecordRepository deliveryRecordRepository) {
        this.eventRecordRepository = eventRecordRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
    }

    @Transactional
    public void tryMarkCompleted(UUID eventId) {
        EventRecord event = eventRecordRepository.findById(eventId).orElseThrow();
        if (event.getProcessingStatus() != ProcessingStatus.PROCESSING) {
            return;
        }
        if (deliveryRecordRepository.countByEvent_IdAndStatus(eventId, DeliveryStatus.PENDING) > 0) {
            return;
        }
        event.setProcessingStatus(ProcessingStatus.COMPLETED);
        eventRecordRepository.save(event);
    }
}