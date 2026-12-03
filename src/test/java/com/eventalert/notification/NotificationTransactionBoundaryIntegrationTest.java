package com.eventalert.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import com.eventalert.service.EventProcessingOrchestrator;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(
        properties = {
            "app.delivery.mode=REAL",
            "spring.mail.host=localhost",
            "spring.mail.port=2525",
            "spring.mail.username=user",
            "spring.mail.password=pass",
            "app.mail.from=ops@example.com"
        })
class NotificationTransactionBoundaryIntegrationTest {

    @Autowired
    private EventProcessingOrchestrator orchestrator;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private AlertRepository alertRepository;

    @MockitoSpyBean
    private EmailNotificationChannel emailNotificationChannel;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void notificationDispatchRunsOutsideActiveDatabaseTransaction() {
        var alert = new com.eventalert.domain.Alert("boundary", EventType.BREAKING_NEWS, true);
        alert.setEmailTo("dest@example.com");
        alert.setSlackEnabled(false);
        alert.setKeywords(java.util.List.of("boundary"));
        alertRepository.saveAndFlush(alert);

        var event =
                new com.eventalert.domain.EventRecord(
                        "wire",
                        "boundary-" + UUID.randomUUID(),
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "boundary headline",
                        ProcessingStatus.PENDING);
        UUID eventId = eventRecordRepository.saveAndFlush(event).getId();

        doAnswer(
                        invocation -> {
                            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                            UUID deliveryId = invocation.<DeliveryCommand>getArgument(0).deliveryId();
                            assertThat(deliveryRecordRepository.findById(deliveryId).orElseThrow().getStatus())
                                    .isEqualTo(DeliveryStatus.PENDING);
                            return new NotificationAttemptResult(DeliveryStatus.SENT, null);
                        })
                .when(emailNotificationChannel)
                .send(any());

        assertThat(orchestrator.processOne()).isTrue();
        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);
    }
}