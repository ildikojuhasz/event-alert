package com.eventalert.repository;

import com.eventalert.domain.EventRecord;
import com.eventalert.domain.ProcessingStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRecordRepository extends JpaRepository<EventRecord, UUID> {

    Optional<EventRecord> findFirstByProcessingStatusOrderByCreatedAtAsc(ProcessingStatus processingStatus);
}