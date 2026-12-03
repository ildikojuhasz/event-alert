package com.eventalert.service;

import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.EventRecordRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventProcessingFailureService {

    private final EventRecordRepository eventRecordRepository;

    public EventProcessingFailureService(EventRecordRepository eventRecordRepository) {
        this.eventRecordRepository = eventRecordRepository;
    }

    @Transactional
    public void markFailed(UUID eventId) {
        eventRecordRepository
                .findById(eventId)
                .ifPresent(
                        event -> {
                            if (event.getProcessingStatus() == ProcessingStatus.PROCESSING) {
                                event.setProcessingStatus(ProcessingStatus.FAILED);
                                eventRecordRepository.save(event);
                            }
                        });
    }
}