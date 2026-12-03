package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.eventalert.domain.Alert;
import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ActiveProfiles("test")
class EventDeliveryPlanningRollbackIntegrationTest {

    @Autowired
    private EventProcessingOrchestrator orchestrator;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private AlertRepository alertRepository;

    @MockitoSpyBean
    private DeliveryRecordRepository deliveryRecordRepositorySpy;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void planningFailureRollsBackPartialDeliveriesAndMarksFailed() {
        Alert alert = new Alert("dual", EventType.BREAKING_NEWS, true);
        alert.setKeywords(java.util.List.of("rollback"));
        alert.setEmailTo("ops@example.com");
        alert.setSlackEnabled(true);
        alertRepository.saveAndFlush(alert);

        EventRecord failingEvent =
                new EventRecord(
                        "wire",
                        "rollback-1",
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "rollback headline",
                        ProcessingStatus.PENDING);
        UUID failingEventId = eventRecordRepository.saveAndFlush(failingEvent).getId();

        AtomicInteger failingEventSaves = new AtomicInteger();
        doAnswer(
                        invocation -> {
                            DeliveryRecord record = invocation.getArgument(0);
                            UUID eventId = record.getEvent().getId();
                            if (eventId.equals(failingEventId) && failingEventSaves.incrementAndGet() >= 2) {
                                throw new RuntimeException("planning interrupted");
                            }
                            DeliveryRecord persisted = invocation.getArgument(0);
                            entityManager.persist(persisted);
                            return persisted;
                        })
                .when(deliveryRecordRepositorySpy)
                .save(any(DeliveryRecord.class));

        assertThat(orchestrator.processOne()).isTrue();
        assertThat(eventRecordRepository.findById(failingEventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.FAILED);
        assertThat(deliveryRecordRepository.count()).isZero();

        alertRepository.deleteAll();
        Alert slackOnly = new Alert("slack-only-recovery", EventType.BREAKING_NEWS, true);
        slackOnly.setKeywords(java.util.List.of("rollback"));
        slackOnly.setSlackEnabled(true);
        alertRepository.saveAndFlush(slackOnly);

        EventRecord nextEvent =
                new EventRecord(
                        "wire",
                        "rollback-2",
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:01Z"),
                        "rollback headline",
                        ProcessingStatus.PENDING);
        eventRecordRepository.saveAndFlush(nextEvent);

        assertThat(orchestrator.processOne()).isTrue();
        assertThat(eventRecordRepository.findById(nextEvent.getId()).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.PROCESSING);
        assertThat(deliveryRecordRepository.countByEvent_Id(nextEvent.getId())).isEqualTo(1);
    }
}