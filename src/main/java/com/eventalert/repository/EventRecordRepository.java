package com.eventalert.repository;

import com.eventalert.domain.EventRecord;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRecordRepository extends JpaRepository<EventRecord, UUID> {
}