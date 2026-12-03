package com.eventalert.repository;

import com.eventalert.domain.Alert;
import com.eventalert.domain.EventType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, UUID> {

    List<Alert> findByEnabledTrueAndEventType(EventType eventType);
}