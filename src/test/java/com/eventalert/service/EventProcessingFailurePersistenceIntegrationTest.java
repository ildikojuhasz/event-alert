package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.EventRecordRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class EventProcessingFailurePersistenceIntegrationTest {

    @Autowired
    private EventProcessingOrchestrator orchestrator;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private com.eventalert.repository.DeliveryRecordRepository deliveryRecordRepository;

    @MockitoBean
    private AlertMatchingService alertMatchingService;

    @MockitoBean
    private EventProcessingFailureService eventProcessingFailureService;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
    }

    @Test
    void orchestratorSurvivesFailurePersistenceErrors() {
        org.mockito.Mockito.when(alertMatchingService.findMatchingAlerts(any()))
                .thenThrow(new RuntimeException("matching failed"));
        doThrow(new RuntimeException("database unavailable")).when(eventProcessingFailureService).markFailed(any());

        EventRecord event =
                new EventRecord(
                        "wire",
                        "fail-persist-" + UUID.randomUUID(),
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Headline",
                        ProcessingStatus.PENDING);
        UUID eventId = eventRecordRepository.saveAndFlush(event).getId();

        assertThat(orchestrator.processOne()).isTrue();
        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.PROCESSING);
    }
}