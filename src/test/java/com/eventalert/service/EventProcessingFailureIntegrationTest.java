package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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
class EventProcessingFailureIntegrationTest {

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private com.eventalert.repository.DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private EventProcessingOrchestrator orchestrator;

    @MockitoBean
    private AlertMatchingService alertMatchingService;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
    }

    @Test
    void unexpectedProcessingFailurePersistsFailedStatus() {
        when(alertMatchingService.findMatchingAlerts(any())).thenThrow(new RuntimeException("matching failed"));

        EventRecord event =
                new EventRecord(
                        "wire",
                        "fail-" + UUID.randomUUID(),
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Headline",
                        ProcessingStatus.PENDING);
        UUID eventId = eventRecordRepository.saveAndFlush(event).getId();

        assertThat(orchestrator.processOne()).isTrue();

        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.FAILED);
    }
}