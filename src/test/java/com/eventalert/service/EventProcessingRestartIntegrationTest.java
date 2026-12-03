package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.EventAlertApplication;
import com.eventalert.domain.Alert;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class EventProcessingRestartIntegrationTest {

    @Test
    void restartPreservesProcessingEligibilityAndStuckState(@TempDir Path tempDir) {
        String jdbcUrl = "jdbc:h2:file:" + tempDir.resolve("processing-restart");
        String datasourceProperty = "--spring.datasource.url=" + jdbcUrl;
        UUID pendingId;
        UUID processingId;

        try (ConfigurableApplicationContext first = startContext(datasourceProperty)) {
            EventRecordRepository eventRecordRepository = first.getBean(EventRecordRepository.class);
            AlertRepository alertRepository = first.getBean(AlertRepository.class);

            Alert alert = new Alert("restart", EventType.BREAKING_NEWS, true);
            alert.setSlackEnabled(true);
            alert.setKeywords(List.of("restart"));
            alertRepository.saveAndFlush(alert);

            EventRecord pending =
                    new EventRecord(
                            "wire",
                            "restart-pending",
                            EventType.BREAKING_NEWS,
                            Instant.parse("2025-06-01T12:00:00Z"),
                            "restart pending headline",
                            ProcessingStatus.PENDING);
            pendingId = eventRecordRepository.saveAndFlush(pending).getId();

            EventRecord processing =
                    new EventRecord(
                            "wire",
                            "restart-processing",
                            EventType.BREAKING_NEWS,
                            Instant.parse("2025-06-01T12:00:01Z"),
                            "restart processing headline",
                            ProcessingStatus.PROCESSING);
            processingId = eventRecordRepository.saveAndFlush(processing).getId();
        }

        try (ConfigurableApplicationContext second = startContext(datasourceProperty)) {
            EventProcessingOrchestrator orchestrator = second.getBean(EventProcessingOrchestrator.class);
            EventRecordRepository eventRecordRepository = second.getBean(EventRecordRepository.class);
            DeliveryRecordRepository deliveryRecordRepository = second.getBean(DeliveryRecordRepository.class);

            assertThat(eventRecordRepository.findById(processingId).orElseThrow().getProcessingStatus())
                    .isEqualTo(ProcessingStatus.PROCESSING);
            assertThat(deliveryRecordRepository.count()).isZero();

            assertThat(orchestrator.processOne()).isTrue();
            assertThat(eventRecordRepository.findById(pendingId).orElseThrow().getProcessingStatus())
                    .isEqualTo(ProcessingStatus.PROCESSING);
            assertThat(deliveryRecordRepository.countByEvent_Id(pendingId)).isEqualTo(1);

            assertThat(orchestrator.processOne()).isFalse();
            assertThat(eventRecordRepository.findById(processingId).orElseThrow().getProcessingStatus())
                    .isEqualTo(ProcessingStatus.PROCESSING);
            assertThat(deliveryRecordRepository.count()).isEqualTo(1);
        }
    }

    private static ConfigurableApplicationContext startContext(String datasourceProperty) {
        return new SpringApplicationBuilder(EventAlertApplication.class)
                .run(
                        datasourceProperty,
                        "--app.security.ingest-api-key=test-ingest-key",
                        "--app.security.operator-username=test-operator",
                        "--app.security.operator-password=test-operator-password",
                        "--app.processing.scheduler-enabled=false",
                        "--server.port=0");
    }
}