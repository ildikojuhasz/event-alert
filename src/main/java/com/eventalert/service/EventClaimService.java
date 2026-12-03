package com.eventalert.service;

import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.EventRecordRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventClaimService {

    private final EventRecordRepository eventRecordRepository;

    public EventClaimService(EventRecordRepository eventRecordRepository) {
        this.eventRecordRepository = eventRecordRepository;
    }

    @Transactional
    public Optional<UUID> claimNextPendingEvent() {
        return eventRecordRepository
                .findFirstByProcessingStatusOrderByCreatedAtAsc(ProcessingStatus.PENDING)
                .map(
                        event -> {
                            event.setProcessingStatus(ProcessingStatus.PROCESSING);
                            eventRecordRepository.saveAndFlush(event);
                            return event.getId();
                        });
    }
}