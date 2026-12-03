package com.eventalert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventalert.config.IngestApiKeyAuthenticationFilter;
import com.eventalert.domain.Alert;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import com.eventalert.support.OperatorCsrfTestSupport;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AlertIntegrationTest {

    private static final String OPERATOR_USER = "test-operator";
    private static final String OPERATOR_PASSWORD = "test-operator-password";
    private static final String INGEST_KEY = "test-ingest-key";

    @Autowired private MockMvc mockMvc;
    @Autowired private AlertRepository alertRepository;
    @Autowired private DeliveryRecordRepository deliveryRecordRepository;
    @Autowired private EventRecordRepository eventRecordRepository;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void createAllEventTypesAndEmptyList() throws Exception {
        mockMvc.perform(OperatorCsrfTestSupport.operatorGet(mockMvc, "/api/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        createBreakingNews("  urgent  ");
        createMarket();
        createEarthquake();

        mockMvc.perform(OperatorCsrfTestSupport.operatorGet(mockMvc, "/api/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void breakingNewsResponseOmitsIncompatibleCriteria() throws Exception {
        UUID id = createBreakingNews("  urgent  ");
        mockMvc.perform(OperatorCsrfTestSupport.operatorGet(mockMvc, "/api/alerts/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keywords[0]").value("urgent"))
                .andExpect(jsonPath("$.criteriaSymbol").doesNotExist())
                .andExpect(jsonPath("$.minAbsChangePercent").doesNotExist())
                .andExpect(jsonPath("$.minMagnitude").doesNotExist());
    }

    @Test
    void fullReplaceClearsObsoleteCriteriaAndEmail() throws Exception {
        UUID id = createMarket();
        Instant createdAt = alertRepository.findById(id).orElseThrow().getCreatedAt();
        Instant beforeReplace = alertRepository.findById(id).orElseThrow().getUpdatedAt();

        mockMvc.perform(
                        OperatorCsrfTestSupport.operatorPut(
                                mockMvc,
                                "/api/alerts/" + id,
                                """
                                {
                                  "name": "Earthquake watch",
                                  "enabled": false,
                                  "eventType": "EARTHQUAKE",
                                  "minMagnitude": 0,
                                  "slackEnabled": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minMagnitude").value(0))
                .andExpect(jsonPath("$.keywords").doesNotExist())
                .andExpect(jsonPath("$.emailTo").doesNotExist());

        Alert persisted = alertRepository.findById(id).orElseThrow();
        assertThat(persisted.getCreatedAt()).isEqualTo(createdAt);
        assertThat(persisted.getUpdatedAt()).isAfterOrEqualTo(beforeReplace);
        assertThat(persisted.getEmailTo()).isNull();
        assertThat(persisted.getCriteriaSymbol()).isNull();
    }

    @Test
    void keywordOnlyPutUpdatesTimestamp() throws Exception {
        UUID id = createBreakingNews("one");
        Instant before = alertRepository.findById(id).orElseThrow().getUpdatedAt();

        String body =
                mockMvc.perform(
                                OperatorCsrfTestSupport.operatorPut(
                                        mockMvc,
                                        "/api/alerts/" + id,
                                        """
                                        {
                                          "name": "Breaking",
                                          "enabled": true,
                                          "eventType": "BREAKING_NEWS",
                                          "keywords": ["one", "two"],
                                          "slackEnabled": true
                                        }
                                        """))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        Instant responseUpdatedAt = Instant.parse(JsonPath.read(body, "$.updatedAt"));
        Alert persisted = alertRepository.findById(id).orElseThrow();
        assertThat(persisted.getUpdatedAt()).isEqualTo(responseUpdatedAt);
        assertThat(persisted.getUpdatedAt()).isAfterOrEqualTo(before);
        mockMvc.perform(OperatorCsrfTestSupport.operatorGet(mockMvc, "/api/alerts/" + id))
                .andExpect(jsonPath("$.keywords[0]").value("one"))
                .andExpect(jsonPath("$.keywords[1]").value("two"));
    }

    @Test
    void rejectsAlertWithoutChannels() throws Exception {
        mockMvc.perform(
                        OperatorCsrfTestSupport.operatorPost(
                                mockMvc,
                                "/api/alerts",
                                """
                                {
                                  "name": "No channels",
                                  "enabled": true,
                                  "eventType": "BREAKING_NEWS",
                                  "slackEnabled": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void producerCannotAccessAlerts() throws Exception {
        mockMvc.perform(
                        get("/api/alerts")
                                .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deletePreservesDeliveryHistoryAndUppercaseUuidNotFound() throws Exception {
        Alert alert = new Alert("Historic", EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alert = alertRepository.saveAndFlush(alert);

        EventRecord event =
                new EventRecord(
                        "src",
                        "ext-1",
                        EventType.BREAKING_NEWS,
                        Instant.parse("2026-01-01T00:00:00Z"),
                        "title",
                        ProcessingStatus.PENDING);
        event = eventRecordRepository.saveAndFlush(event);
        deliveryRecordRepository.saveAndFlush(
                new DeliveryRecord(event, alert, DeliveryChannel.SLACK, DeliveryStatus.SIMULATED, null));

        mockMvc.perform(OperatorCsrfTestSupport.operatorDelete(mockMvc, "/api/alerts/" + alert.getId()))
                .andExpect(status().isNoContent());

        String uppercaseId = alert.getId().toString().toUpperCase(java.util.Locale.ROOT);
        mockMvc.perform(OperatorCsrfTestSupport.operatorGet(mockMvc, "/api/alerts/" + uppercaseId))
                .andExpect(status().isNotFound());

        assertThat(deliveryRecordRepository.findAll().getFirst().getAlertName()).isEqualTo("Historic");
    }

  @Test
  void postWithoutCsrfForbidden() throws Exception {
    mockMvc.perform(
            post("/api/alerts")
                .with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "x",
                      "enabled": true,
                      "eventType": "BREAKING_NEWS",
                      "slackEnabled": true
                    }
                    """))
        .andExpect(status().isForbidden());
  }

  @Test
  void csrfCookieIsHttpOnlyOnAlertWrite() throws Exception {
    var csrf =
        mockMvc.perform(get("/api/csrf").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD))).andReturn();
    Cookie cookie = csrf.getResponse().getCookie("XSRF-TOKEN");
    assertThat(cookie).isNotNull();
    assertThat(cookie.isHttpOnly()).isTrue();
  }

    private UUID createBreakingNews(String keyword) throws Exception {
        String payload =
                """
                {
                  "name": "Breaking",
                  "enabled": true,
                  "eventType": "BREAKING_NEWS",
                  "keywords": ["%s"],
                  "slackEnabled": true
                }
                """
                        .formatted(keyword.trim());
        String body =
                mockMvc.perform(OperatorCsrfTestSupport.operatorPost(mockMvc, "/api/alerts", payload))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private UUID createMarket() throws Exception {
        String body =
                mockMvc.perform(
                                OperatorCsrfTestSupport.operatorPost(
                                        mockMvc,
                                        "/api/alerts",
                                        """
                                        {
                                          "name": "Market",
                                          "enabled": true,
                                          "eventType": "MARKET_MOVEMENT",
                                          "criteriaSymbol": "aapl",
                                          "minAbsChangePercent": 0,
                                          "emailTo": "ops@example.com",
                                          "slackEnabled": false
                                        }
                                        """))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private UUID createEarthquake() throws Exception {
        String body =
                mockMvc.perform(
                                OperatorCsrfTestSupport.operatorPost(
                                        mockMvc,
                                        "/api/alerts",
                                        """
                                        {
                                          "name": "Quake",
                                          "enabled": true,
                                          "eventType": "EARTHQUAKE",
                                          "minMagnitude": 1.5,
                                          "slackEnabled": true
                                        }
                                        """))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }
}