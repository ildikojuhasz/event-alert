package com.eventalert.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.notification.NotificationFailureDescriptions;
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

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(
        properties = {
            "app.delivery.mode=REAL",
            "spring.mail.host=localhost",
            "spring.mail.port=2525",
            "spring.mail.username=user",
            "spring.mail.password=pass",
            "app.mail.from=ops@example.com",
            "app.slack.webhook-url=https://hooks.slack.com/services/T/B/X"
        })
class RealModeMixedDeliveryIntegrationTest {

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

    @MockitoSpyBean
    private SlackNotificationChannel slackNotificationChannel;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void mixedChannelOutcomesCompleteEventWithoutRetry() {
        var alert = new com.eventalert.domain.Alert("dual", EventType.BREAKING_NEWS, true);
        alert.setEmailTo("dest@example.com");
        alert.setSlackEnabled(true);
        alert.setKeywords(java.util.List.of("dual"));
        alertRepository.saveAndFlush(alert);

        var event =
                new com.eventalert.domain.EventRecord(
                        "wire",
                        "dual-" + UUID.randomUUID(),
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "dual channel headline",
                        ProcessingStatus.PENDING);
        UUID eventId = eventRecordRepository.saveAndFlush(event).getId();

        doAnswer(invocation -> new NotificationAttemptResult(DeliveryStatus.SENT, null))
                .when(emailNotificationChannel)
                .send(any());
        doAnswer(invocation -> NotificationAttemptResult.failed(NotificationFailureDescriptions.SLACK_HTTP_FAILURE + " 500"))
                .when(slackNotificationChannel)
                .send(any());

        assertThat(orchestrator.processOne()).isTrue();

        var deliveries = deliveryRecordRepository.findByEvent_Id(eventId);
        assertThat(deliveries).hasSize(2);
        assertThat(deliveries).anyMatch(d -> d.getChannel() == DeliveryChannel.EMAIL && d.getStatus() == DeliveryStatus.SENT);
        assertThat(deliveries).anyMatch(d -> d.getChannel() == DeliveryChannel.SLACK && d.getStatus() == DeliveryStatus.FAILED);
        assertThat(deliveries).allMatch(d -> d.getAttemptedAt() != null);
        assertThat(deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.FAILED))
                .allMatch(d -> d.getErrorMessage() != null && !d.getErrorMessage().isBlank());
        assertThat(deliveries.stream().filter(d -> d.getStatus() != DeliveryStatus.FAILED))
                .allMatch(d -> d.getErrorMessage() == null);

        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);

        assertThat(orchestrator.processOne()).isFalse();
        assertThat(deliveries).hasSize(2);
    }
}