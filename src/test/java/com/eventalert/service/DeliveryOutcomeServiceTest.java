package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eventalert.domain.Alert;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.notification.NotificationAttemptResult;
import com.eventalert.notification.NotificationFailureDescriptions;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class DeliveryOutcomeServiceTest {

    @Autowired
    private DeliveryOutcomeService deliveryOutcomeService;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private AlertRepository alertRepository;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void acceptsTerminalTransitionsFromPending() {
        DeliveryRecord delivery = persistPendingDelivery();
        Instant attemptedAt = Instant.parse("2025-06-01T12:00:10Z");

        deliveryOutcomeService.record(delivery.getId(), new NotificationAttemptResult(DeliveryStatus.SIMULATED, null), attemptedAt);

        DeliveryRecord persisted = deliveryRecordRepository.findById(delivery.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(DeliveryStatus.SIMULATED);
        assertThat(persisted.getAttemptedAt()).isEqualTo(attemptedAt);
    }

    @Test
    void rejectsTerminalOverwrite() {
        DeliveryRecord delivery = persistPendingDelivery();
        deliveryOutcomeService.record(
                delivery.getId(), new NotificationAttemptResult(DeliveryStatus.SIMULATED, null), Instant.now().truncatedTo(ChronoUnit.MICROS));

        assertThatThrownBy(() ->
                        deliveryOutcomeService.record(
                                delivery.getId(),
                                NotificationAttemptResult.failed(NotificationFailureDescriptions.SMTP_COMMUNICATION_FAILED),
                                Instant.now()))
                .isInstanceOf(NotificationExecutionException.class);
    }

    private DeliveryRecord persistPendingDelivery() {
        EventRecord event =
                new EventRecord(
                        "wire",
                        "delivery-" + UUID.randomUUID(),
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Headline",
                        ProcessingStatus.PROCESSING);
        event = eventRecordRepository.saveAndFlush(event);
        Alert alert = new Alert("a", EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alert.setKeywords(java.util.List.of("news"));
        alert = alertRepository.saveAndFlush(alert);
        DeliveryRecord delivery =
                new DeliveryRecord(event, alert, DeliveryChannel.SLACK, DeliveryStatus.PENDING, null);
        return deliveryRecordRepository.saveAndFlush(delivery);
    }
}