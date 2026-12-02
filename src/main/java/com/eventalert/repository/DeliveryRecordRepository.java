package com.eventalert.repository;

import com.eventalert.domain.DeliveryRecord;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryRecordRepository extends JpaRepository<DeliveryRecord, UUID> {
}