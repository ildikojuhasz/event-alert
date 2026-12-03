package com.eventalert.repository;

import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryRecordRepository extends JpaRepository<DeliveryRecord, UUID> {

    List<DeliveryRecord> findByEvent_Id(UUID eventId);

    long countByEvent_Id(UUID eventId);

    List<DeliveryRecord> findByEvent_IdAndStatus(UUID eventId, DeliveryStatus status);

    long countByEvent_IdAndStatus(UUID eventId, DeliveryStatus status);
}