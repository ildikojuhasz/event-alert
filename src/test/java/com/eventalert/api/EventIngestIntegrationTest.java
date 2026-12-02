package com.eventalert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventalert.config.IngestApiKeyAuthenticationFilter;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.EventRecordRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EventIngestIntegrationTest {

    private static final String INGEST_KEY = "test-ingest-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private com.eventalert.repository.DeliveryRecordRepository deliveryRecordRepository;

    @Value("${local.server.port}")
    private int port;

    @BeforeEach
    void cleanEvents() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
    }

    @Test
    void breakingNewsIngestSucceeds() throws Exception {
        String payload =
                """
                {
                  "source": "wire",
                  "externalId": "bn-1",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "Headline"
                }
                """;

        String response =
                mockMvc.perform(authorizedPost(payload)).andExpect(status().isCreated()).andReturn().getResponse()
                        .getContentAsString();

        UUID id = UUID.fromString(JsonPath.read(response, "$.id"));
        var event = eventRecordRepository.findById(id).orElseThrow();
        assertThat(event.getProcessingStatus()).isEqualTo(ProcessingStatus.PENDING);
        assertThat(event.getEventType()).isEqualTo(EventType.BREAKING_NEWS);
    }

    @Test
    void marketMovementNormalizesSymbolAndAllowsSignedChangePercent() throws Exception {
        String payload =
                """
                {
                  "source": "market-feed",
                  "externalId": "m-1",
                  "eventType": "MARKET_MOVEMENT",
                  "occurredAt": "2025-06-01T15:00:00+02:00",
                  "title": "Move",
                  "symbol": " aapl ",
                  "changePercent": -4.25
                }
                """;

        String response =
                mockMvc.perform(authorizedPost(payload)).andExpect(status().isCreated()).andReturn().getResponse()
                        .getContentAsString();

        UUID id = UUID.fromString(JsonPath.read(response, "$.id"));
        var event = eventRecordRepository.findById(id).orElseThrow();
        assertThat(event.getSymbol()).isEqualTo("AAPL");
        assertThat(event.getChangePercent()).isEqualTo(-4.25);
    }

    @Test
    void earthquakeAllowsNegativeMagnitude() throws Exception {
        String payload =
                """
                {
                  "source": "usgs",
                  "externalId": "eq-1",
                  "eventType": "EARTHQUAKE",
                  "occurredAt": "2025-06-01T08:00:00-05:00",
                  "title": "Tremor",
                  "magnitude": -0.2
                }
                """;

        mockMvc.perform(authorizedPost(payload)).andExpect(status().isCreated());
    }

    @Test
    void duplicateSubmissionReturnsConflict() throws Exception {
        String payload = breakingNewsPayload("dup-1");
        mockMvc.perform(authorizedPost(payload)).andExpect(status().isCreated());
        mockMvc.perform(authorizedPost(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EVENT"));
    }

    @Test
    void duplicateWithChangedPayloadStillConflicts() throws Exception {
        String first =
                """
                {
                  "source": "wire",
                  "externalId": "dup-2",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "A"
                }
                """;
        String second =
                """
                {
                  "source": "wire",
                  "externalId": "dup-2",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "B"
                }
                """;

        mockMvc.perform(authorizedPost(first)).andExpect(status().isCreated());
        mockMvc.perform(authorizedPost(second)).andExpect(status().isConflict());
        assertThat(eventRecordRepository.findAll()).hasSize(1);
        assertThat(eventRecordRepository.findAll().getFirst().getTitle()).isEqualTo("A");
    }

    @Test
    void concurrentDuplicateSubmissionsPersistOnlyOne() throws Exception {
        String payload = breakingNewsPayload("concurrent-1");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> outcomes = new ArrayList<>();

        RestClient client =
                RestClient.builder().baseUrl("http://localhost:" + port).build();

        for (int i = 0; i < 2; i++) {
            outcomes.add(
                    executor.submit(
                            () -> {
                                ready.countDown();
                                start.await();
                                try {
                                    ResponseEntity<String> response =
                                            client.post()
                                                    .uri("/api/events")
                                                    .header(
                                                            IngestApiKeyAuthenticationFilter.API_KEY_HEADER,
                                                            INGEST_KEY)
                                                    .contentType(MediaType.APPLICATION_JSON)
                                                    .body(payload)
                                                    .retrieve()
                                                    .toEntity(String.class);
                                    return response.getStatusCode().value();
                                } catch (HttpClientErrorException ex) {
                                    return ex.getStatusCode().value();
                                }
                            }));
        }

        assertThat(ready.await(30, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        executor.shutdown();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : outcomes) {
            statuses.add(future.get(30, TimeUnit.SECONDS));
        }
        assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(eventRecordRepository.findAll()).hasSize(1);
    }

    @Test
    void unauthorizedWithoutApiKey() throws Exception {
        mockMvc.perform(
                        post("/api/events")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(breakingNewsPayload("x")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsUnknownProperty() throws Exception {
        String payload =
                """
                {
                  "source": "wire",
                  "externalId": "u-1",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H",
                  "extra": true
                }
                """;
        mockMvc.perform(authorizedPost(payload)).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTimestampWithoutOffset() throws Exception {
        String payload =
                """
                {
                  "source": "wire",
                  "externalId": "t-1",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00",
                  "title": "H"
                }
                """;
        mockMvc.perform(authorizedPost(payload)).andExpect(status().isBadRequest());
    }

  @Test
  void rejectsIncompatibleFieldsForBreakingNews() throws Exception {
    String payload =
        """
        {
          "source": "wire",
          "externalId": "i-1",
          "eventType": "BREAKING_NEWS",
          "occurredAt": "2025-06-01T12:00:00Z",
          "title": "H",
          "symbol": "AAPL"
        }
        """;
    mockMvc.perform(authorizedPost(payload)).andExpect(status().isBadRequest());
  }

    private static String breakingNewsPayload(String externalId) {
        return """
                {
                  "source": "wire",
                  "externalId": "%s",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "Headline"
                }
                """
                .formatted(externalId);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authorizedPost(
            String payload) {
        return post("/api/events")
                .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload);
    }
}