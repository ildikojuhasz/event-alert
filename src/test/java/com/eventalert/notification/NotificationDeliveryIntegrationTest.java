package com.eventalert.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventalert.config.IngestApiKeyAuthenticationFilter;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import com.eventalert.service.EventProcessingOrchestrator;
import com.jayway.jsonpath.JsonPath;
import com.eventalert.notification.NotificationFailureDescriptions;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationDeliveryIntegrationTest {

    private static final String INGEST_KEY = "test-ingest-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventProcessingOrchestrator orchestrator;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private com.eventalert.repository.AlertRepository alertRepository;

    @MockitoSpyBean
    private NotificationDispatcher notificationDispatcher;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void ingestRemainsIndependentWhileNotificationTransportIsBlocked() throws Exception {
        var alert = new com.eventalert.domain.Alert("slow", com.eventalert.domain.EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alert.setKeywords(java.util.List.of("slow"));
        alertRepository.saveAndFlush(alert);

        String payloadA =
                """
                {
                  "source": "wire",
                  "externalId": "slow-a-%s",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "slow headline"
                }
                """
                        .formatted(UUID.randomUUID());
        String responseA =
                mockMvc.perform(
                                post("/api/events")
                                        .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payloadA))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        UUID eventA = UUID.fromString(JsonPath.read(responseA, "$.id"));

        CountDownLatch dispatchStarted = new CountDownLatch(1);
        CountDownLatch releaseTransport = new CountDownLatch(1);
        doAnswer(
                        invocation -> {
                            dispatchStarted.countDown();
                            assertThat(releaseTransport.await(5, TimeUnit.SECONDS)).isTrue();
                            return invocation.callRealMethod();
                        })
                .when(notificationDispatcher)
                .dispatch(any());

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            var processing = executor.submit(() -> orchestrator.processOne());
            assertThat(dispatchStarted.await(5, TimeUnit.SECONDS)).isTrue();

            String payloadB =
                    """
                    {
                      "source": "wire",
                      "externalId": "slow-b-%s",
                      "eventType": "BREAKING_NEWS",
                      "occurredAt": "2025-06-01T12:00:01Z",
                      "title": "slow headline"
                    }
                    """
                            .formatted(UUID.randomUUID());
            mockMvc.perform(
                            post("/api/events")
                                    .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payloadB))
                    .andExpect(status().isCreated());

            assertThat(eventRecordRepository.findAll().stream()
                            .anyMatch(e -> e.getProcessingStatus() == ProcessingStatus.PENDING
                                    && !e.getId().equals(eventA)))
                    .isTrue();

            releaseTransport.countDown();
            processing.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(eventRecordRepository.findById(eventA).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);
    }

    @Test
    void partialFailuresStillCompleteEvent() {
        com.eventalert.domain.Alert emailAlert =
                new com.eventalert.domain.Alert("e1", com.eventalert.domain.EventType.BREAKING_NEWS, true);
        emailAlert.setEmailTo("one@example.com");
        emailAlert.setSlackEnabled(false);
        emailAlert.setKeywords(java.util.List.of("news"));
        alertRepository.saveAndFlush(emailAlert);

        com.eventalert.domain.Alert slackAlert =
                new com.eventalert.domain.Alert("s1", com.eventalert.domain.EventType.BREAKING_NEWS, true);
        slackAlert.setSlackEnabled(true);
        slackAlert.setKeywords(java.util.List.of("news"));
        alertRepository.saveAndFlush(slackAlert);

        var event =
                new com.eventalert.domain.EventRecord(
                        "wire",
                        "mixed-" + UUID.randomUUID(),
                        com.eventalert.domain.EventType.BREAKING_NEWS,
                        java.time.Instant.parse("2025-06-01T12:00:00Z"),
                        "Daily news",
                        ProcessingStatus.PENDING);
        UUID eventId = eventRecordRepository.saveAndFlush(event).getId();

        doAnswer(
                        invocation -> {
                            DeliveryCommand cmd = invocation.getArgument(0);
                            if (cmd.channel() == com.eventalert.domain.DeliveryChannel.EMAIL) {
                                return NotificationAttemptResult.failed(
                                        NotificationFailureDescriptions.SMTP_COMMUNICATION_FAILED);
                            }
                            return invocation.callRealMethod();
                        })
                .when(notificationDispatcher)
                .dispatch(any());

        orchestrator.processOne();

        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);
        assertThat(deliveryRecordRepository.findByEvent_Id(eventId))
                .extracting(d -> d.getStatus())
                .containsExactlyInAnyOrder(DeliveryStatus.FAILED, DeliveryStatus.SIMULATED);
    }
}