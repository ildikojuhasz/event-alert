package com.eventalert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventalert.config.IngestApiKeyAuthenticationFilter;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.EventRecordRepository;
import com.eventalert.service.EventIngestValidator;
import java.time.Instant;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EventIngestValidationIntegrationTest {

    private static final String INGEST_KEY = "test-ingest-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private com.eventalert.repository.DeliveryRecordRepository deliveryRecordRepository;

    @BeforeEach
    void cleanEvents() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
    }

    @ParameterizedTest
    @MethodSource("validEventPayloads")
    void validPayloadsPersistPending(String payload, String externalId) throws Exception {
        mockMvc.perform(authorizedPost(payload)).andExpect(status().isCreated());

        var events = eventRecordRepository.findAll();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getExternalId()).isEqualTo(externalId);
        assertThat(events.getFirst().getProcessingStatus()).isEqualTo(ProcessingStatus.PENDING);
        assertThat(events.getFirst().getId()).isNotNull();
    }

    private static Stream<Arguments> validEventPayloads() {
        return Stream.of(
                Arguments.of(
                        """
                        {
                          "source": "wire",
                          "externalId": "valid-bn",
                          "eventType": "BREAKING_NEWS",
                          "occurredAt": "2025-06-01T12:00:00Z",
                          "title": "Headline"
                        }
                        """,
                        "valid-bn"),
                Arguments.of(
                        """
                        {
                          "source": "wire",
                          "externalId": "valid-market-zero",
                          "eventType": "MARKET_MOVEMENT",
                          "occurredAt": "2025-06-01T12:00:00Z",
                          "title": "Flat",
                          "symbol": "msft",
                          "changePercent": 0
                        }
                        """,
                        "valid-market-zero"),
                Arguments.of(
                        """
                        {
                          "source": "wire",
                          "externalId": "valid-offset",
                          "eventType": "BREAKING_NEWS",
                          "occurredAt": "2025-06-01T09:00:00+02:00",
                          "title": "Offset"
                        }
                        """,
                        "valid-offset"));
    }

    @ParameterizedTest
    @MethodSource("invalidPayloads")
    void rejectedPayloadsReturnValidationError(String payload) throws Exception {
        mockMvc.perform(authorizedPost(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(eventRecordRepository.count()).isZero();
    }

    private static Stream<String> invalidPayloads() {
        String base =
                """
                {
                  "source": "wire",
                  "externalId": "x",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H"
                }
                """;
        return Stream.of(
                base.replace("\"title\": \"H\"", "\"title\": null"),
                base.replace("\"source\": \"wire\"", "\"source\": null"),
                base.replace("\"externalId\": \"x\"", "\"externalId\": \"   \""),
                """
                {
                  "source": "wire",
                  "externalId": "x",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00",
                  "title": "H"
                }
                """,
                """
                {
                  "source": "wire",
                  "externalId": "x",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H",
                  "magnitude": null
                }
                """,
                """
                {
                  "source": "wire",
                  "externalId": "x",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H",
                  "changePercent": "1.5"
                }
                """,
                """
                {
                  "source": 1,
                  "externalId": "x",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H"
                }
                """,
                """
                {
                  "source": "wire",
                  "externalId": "x",
                  "eventType": 0,
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H"
                }
                """,
                """
                {
                  "source": "wire",
                  "externalId": "x",
                  "eventType": "MARKET_MOVEMENT",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H",
                  "symbol": "AAPL",
                  "changePercent": null
                }
                """,
                """
                {
                  "source": "wire",
                  "externalId": "x",
                  "eventType": "MARKET_MOVEMENT",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "H",
                  "symbol": "AAPL",
                  "changePercent": 1e400
                }
                """);
    }

    @Test
    void offsetTimestampStoredAsInstant() throws Exception {
        String payload =
                """
                {
                  "source": "wire",
                  "externalId": "instant-1",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T10:00:00+02:00",
                  "title": "H"
                }
                """;
        mockMvc.perform(authorizedPost(payload)).andExpect(status().isCreated());

        Instant occurredAt = eventRecordRepository.findAll().getFirst().getOccurredAt();
        assertThat(occurredAt).isEqualTo(Instant.parse("2025-06-01T08:00:00Z"));
    }

    @Test
    void titleMaxLengthBoundaryRejected() throws Exception {
        String tooLong = "a".repeat(EventIngestValidator.MAX_TITLE_LENGTH + 1);
        String payload =
                """
                {
                  "source": "wire",
                  "externalId": "len",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "%s"
                }
                """
                        .formatted(tooLong);

        mockMvc.perform(authorizedPost(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authorizedPost(
            String payload) {
        return post("/api/events")
                .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload);
    }
}