package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventalert.config.IngestApiKeyAuthenticationFilter;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestPropertySource(
        properties = {
            "app.processing.scheduler-enabled=true",
            "app.processing.poll-interval-ms=100",
            "app.processing.max-events-per-poll=1"
        })
class EventProcessingSchedulerIntegrationTest {

    private static final String INGEST_KEY = "test-ingest-key";

    @DynamicPropertySource
    static void isolateDatabase(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:h2:mem:scheduler-isolated-" + UUID.randomUUID() + ";MODE=PostgreSQL");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private AlertRepository alertRepository;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void backgroundSchedulerDiscoversAndProcessesPendingEvent() throws Exception {
        var alert = new com.eventalert.domain.Alert("sched", EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alert.setKeywords(List.of("sched"));
        alertRepository.saveAndFlush(alert);

        String payload =
                """
                {
                  "source": "wire",
                  "externalId": "sched-%s",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "sched headline"
                }
                """
                        .formatted(UUID.randomUUID());

        String response =
                mockMvc.perform(
                                post("/api/events")
                                        .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(payload))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        UUID eventId = UUID.fromString(JsonPath.read(response, "$.id"));

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(
                        () -> {
                            assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                                    .isEqualTo(ProcessingStatus.COMPLETED);
                            assertThat(deliveryRecordRepository.countByEvent_Id(eventId)).isEqualTo(1);
                            assertThat(
                                            deliveryRecordRepository.findByEvent_Id(eventId).getFirst().getStatus())
                                    .isEqualTo(com.eventalert.domain.DeliveryStatus.SIMULATED);
                        });
    }
}