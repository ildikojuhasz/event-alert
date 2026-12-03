package com.eventalert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import com.eventalert.notification.NotificationFailureDescriptions;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import com.eventalert.service.EventProcessingOrchestrator;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminReadIntegrationTest {

    private static final String OPERATOR_USER = "test-operator";
    private static final String OPERATOR_PASSWORD = "test-operator-password";
    private static final String INGEST_KEY = "test-ingest-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private com.eventalert.repository.AlertRepository alertRepository;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private EventProcessingOrchestrator orchestrator;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void adminEmptyStateShowsAllThreeMessages() throws Exception {
        String html =
                mockMvc.perform(get("/admin").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertThat(html).contains("No alerts configured.");
        assertThat(html).contains("No events ingested.");
        assertThat(html).contains("No delivery records.");
    }

    @ParameterizedTest
    @MethodSource("operatorReadEndpoints")
    void missingOperatorCredentialsRejectedOnReadEndpoints(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request).andExpect(status().isUnauthorized());
    }

  @ParameterizedTest
    @MethodSource("operatorReadEndpoints")
    void ingestApiKeyRejectedOnReadEndpoints(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @MethodSource("operatorReadEndpoints")
    void wrongOperatorPasswordRejected(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(httpBasic(OPERATOR_USER, "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @MethodSource("operatorReadEndpoints")
    void wrongOperatorUsernameRejected(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(httpBasic("wrong-user", OPERATOR_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    private static List<MockHttpServletRequestBuilder> operatorReadEndpoints() {
        return List.of(get("/api/events"), get("/api/deliveries"), get("/admin"));
    }

    @Test
    void earthquakeSummarySurvivesIngestAndReadApi() throws Exception {
        String externalId = "eq-read-" + UUID.randomUUID();
        mockMvc.perform(
                        post("/api/events")
                                .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {
                                          "source": "usgs",
                                          "externalId": "%s",
                                          "eventType": "EARTHQUAKE",
                                          "occurredAt": "2025-06-01T12:00:00Z",
                                          "title": "Quake",
                                          "summary": "summary survives",
                                          "magnitude": 3.5
                                        }
                                        """
                                                .formatted(externalId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/events").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].summary").value("summary survives"))
                .andExpect(jsonPath("$[0].magnitude").value(3.5))
                .andExpect(jsonPath("$[0].symbol").doesNotExist())
                .andExpect(jsonPath("$[0].changePercent").doesNotExist());
    }

    @Test
    void eventReadDtoMapsAllThreeEventTypes() throws Exception {
        ingest(
                """
                {
                  "source": "wire",
                  "externalId": "bn-%s",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "News",
                  "summary": "lead"
                }
                """
                        .formatted(UUID.randomUUID()));
        ingest(
                """
                {
                  "source": "feed",
                  "externalId": "mkt-%s",
                  "eventType": "MARKET_MOVEMENT",
                  "occurredAt": "2025-06-01T12:01:00Z",
                  "title": "Move",
                  "symbol": "msft",
                  "changePercent": -2.1
                }
                """
                        .formatted(UUID.randomUUID()));
        ingest(
                """
                {
                  "source": "usgs",
                  "externalId": "eq-%s",
                  "eventType": "EARTHQUAKE",
                  "occurredAt": "2025-06-01T12:02:00Z",
                  "title": "Quake",
                  "summary": "felt",
                  "magnitude": 2.0
                }
                """
                        .formatted(UUID.randomUUID()));

        mockMvc.perform(get("/api/events").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eventType == 'BREAKING_NEWS')].summary").value("lead"))
                .andExpect(jsonPath("$[?(@.eventType == 'MARKET_MOVEMENT')].symbol").value("MSFT"))
                .andExpect(jsonPath("$[?(@.eventType == 'MARKET_MOVEMENT')].magnitude").doesNotExist())
                .andExpect(jsonPath("$[?(@.eventType == 'EARTHQUAKE')].summary").value("felt"));
    }

    @Test
    void readApiExposesAllProcessingStatuses() throws Exception {
        persistEvent("s1", ProcessingStatus.PENDING);
        persistEvent("s2", ProcessingStatus.PROCESSING);
        persistEvent("s3", ProcessingStatus.COMPLETED);
        persistEvent("s4", ProcessingStatus.FAILED);

        mockMvc.perform(get("/api/events").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(
                                "$[*].processingStatus",
                                org.hamcrest.Matchers.containsInAnyOrder(
                                        "PENDING", "PROCESSING", "COMPLETED", "FAILED")));
    }

    @Test
    void readApiExposesAllDeliveryStatuses() throws Exception {
        EventRecord event = persistEvent("d-status", ProcessingStatus.COMPLETED);
        Alert alert = saveSlackAlert("delivery-status");
        for (DeliveryStatus status : DeliveryStatus.values()) {
            DeliveryRecord delivery = new DeliveryRecord(event, alert, DeliveryChannel.SLACK, status, null);
            if (status == DeliveryStatus.FAILED) {
                delivery.setErrorMessage(NotificationFailureDescriptions.SLACK_TIMEOUT);
                delivery.setAttemptedAt(Instant.parse("2025-06-01T13:00:00Z"));
            } else if (status != DeliveryStatus.PENDING) {
                delivery.setAttemptedAt(Instant.parse("2025-06-01T13:00:00Z"));
            }
            deliveryRecordRepository.saveAndFlush(delivery);
        }

        mockMvc.perform(get("/api/deliveries").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(
                                "$[*].status",
                                org.hamcrest.Matchers.containsInAnyOrder(
                                        "PENDING", "SIMULATED", "SENT", "FAILED")))
                .andExpect(
                        jsonPath("$[?(@.status == 'FAILED')].errorMessage")
                                .value(NotificationFailureDescriptions.SLACK_TIMEOUT));
    }

    @Test
    void deliveriesRemainAfterAlertDeletion() throws Exception {
        Alert alert = saveSlackAlert("historical");
        EventRecord event = persistEvent("hist-1", ProcessingStatus.COMPLETED);
        DeliveryRecord delivery =
                new DeliveryRecord(event, alert, DeliveryChannel.SLACK, DeliveryStatus.SIMULATED, null);
        delivery.setAttemptedAt(Instant.now());
        UUID alertId = alert.getId();
        String alertName = alert.getName();
        deliveryRecordRepository.saveAndFlush(delivery);

        alertRepository.deleteById(alertId);

        mockMvc.perform(get("/api/deliveries").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertId").value(alertId.toString()))
                .andExpect(jsonPath("$[0].alertName").value(alertName));
    }

    @Test
    void capturedEmailRecipientUnchangedAfterAlertUpdate() throws Exception {
        Alert alert = new Alert("recipient", EventType.BREAKING_NEWS, true);
        alert.setEmailTo("captured@example.com");
        alert.setSlackEnabled(false);
        alert.setKeywords(List.of("recipient"));
        alert = alertRepository.saveAndFlush(alert);
        EventRecord event = persistEvent("recip-1", ProcessingStatus.COMPLETED);
        DeliveryRecord delivery =
                new DeliveryRecord(
                        event, alert, DeliveryChannel.EMAIL, DeliveryStatus.SIMULATED, alert.getEmailTo());
        delivery.setAttemptedAt(Instant.now());
        deliveryRecordRepository.saveAndFlush(delivery);

        alert.setEmailTo("changed@example.com");
        alertRepository.saveAndFlush(alert);

        mockMvc.perform(get("/api/deliveries").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].emailRecipient").value("captured@example.com"));
    }

    @Test
    void readResponsesDoNotExposeTransportSecrets() throws Exception {
        Alert alert = saveSlackAlert("secret");
        EventRecord event = persistEvent("sec-1", ProcessingStatus.COMPLETED);
        DeliveryRecord delivery =
                new DeliveryRecord(
                        event,
                        alert,
                        DeliveryChannel.EMAIL,
                        DeliveryStatus.FAILED,
                        "dest@example.com");
        delivery.setErrorMessage(NotificationFailureDescriptions.MISSING_SMTP_HOST);
        delivery.setAttemptedAt(Instant.now());
        deliveryRecordRepository.saveAndFlush(delivery);

        String eventsJson =
                mockMvc.perform(get("/api/events").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String deliveriesJson =
                mockMvc.perform(get("/api/deliveries").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String adminHtml =
                mockMvc.perform(get("/admin").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertThat(eventsJson.toLowerCase()).doesNotContain("password").doesNotContain("webhook");
        assertThat(deliveriesJson.toLowerCase()).doesNotContain("password").doesNotContain("hooks.slack.com");
        assertThat(adminHtml.toLowerCase()).doesNotContain("password").doesNotContain("hooks.slack.com");
    }

    @Test
    void htmlInTitlesAndAlertNamesIsEscapedOnAdminPage() throws Exception {
        Alert alert = new Alert("<i>Alert</i><script>evil()</script>", EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alert.setKeywords(List.of("escape"));
        alertRepository.saveAndFlush(alert);

        String eventId =
                ingest(
                                """
                                {
                                  "source": "wire",
                                  "externalId": "esc-%s",
                                  "eventType": "BREAKING_NEWS",
                                  "occurredAt": "2025-06-01T12:00:00Z",
                                  "title": "<b>Breaking</b><script>alert(1)</script>"
                                }
                                """
                                        .formatted(UUID.randomUUID()))
                        .getResponse()
                        .getContentAsString();
        orchestrator.processOne();

        String html =
                mockMvc.perform(get("/admin").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertThat(html).doesNotContain("<script>");
        assertThat(html).contains("&lt;script&gt;");
        assertThat(html).contains("&lt;i&gt;Alert&lt;/i&gt;");
        assertThat((Object) JsonPath.read(eventId, "$.id")).isNotNull();
    }

    @Test
    void adminShowsAnyEventCriteriaForBroadAlert() throws Exception {
        Alert alert = new Alert("broad", EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alertRepository.saveAndFlush(alert);

        String html =
                mockMvc.perform(get("/admin").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertThat(html).contains("Any event of this type");
    }

    @Test
    void workflowUsesCapturedEventIdForReadAssertions() throws Exception {
        var alert = new Alert("read-flow", EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alert.setKeywords(List.of("workflow-id"));
        alertRepository.saveAndFlush(alert);

        MvcResult ingestResult =
                mockMvc.perform(
                                post("/api/events")
                                        .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {
                                                  "source": "wire",
                                                  "externalId": "%s",
                                                  "eventType": "BREAKING_NEWS",
                                                  "occurredAt": "2025-06-01T12:00:00Z",
                                                  "title": "workflow-id headline"
                                                }
                                                """
                                                        .formatted(UUID.randomUUID())))
                        .andExpect(status().isCreated())
                        .andReturn();
        UUID eventId = UUID.fromString(JsonPath.read(ingestResult.getResponse().getContentAsString(), "$.id"));

        orchestrator.processOne();

        mockMvc.perform(get("/api/events").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].processingStatus".formatted(eventId)).value("COMPLETED"));

        mockMvc.perform(get("/api/deliveries").with(httpBasic(OPERATOR_USER, OPERATOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.eventId == '%s')].status".formatted(eventId)).value("SIMULATED"))
                .andExpect(jsonPath("$[?(@.eventId == '%s')].alertName".formatted(eventId)).value("read-flow"));
    }

    private MvcResult ingest(String body) throws Exception {
        return mockMvc.perform(
                        post("/api/events")
                                .header(IngestApiKeyAuthenticationFilter.API_KEY_HEADER, INGEST_KEY)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private EventRecord persistEvent(String externalId, ProcessingStatus status) {
        EventRecord event =
                new EventRecord(
                        "fixture",
                        externalId + "-" + UUID.randomUUID(),
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "title",
                        status);
        return eventRecordRepository.saveAndFlush(event);
    }

    private Alert saveSlackAlert(String name) {
        Alert alert = new Alert(name, EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        return alertRepository.saveAndFlush(alert);
    }
}