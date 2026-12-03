package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.jayway.jsonpath.JsonPath;
import java.util.List;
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
class EventProcessingIntegrationTest {

    private static final String INGEST_KEY = "test-ingest-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private EventProcessingOrchestrator orchestrator;

    @Autowired
    private EventClaimService eventClaimService;

    @BeforeEach
    void clean() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void ingestDoesNotProcessSynchronously() throws Exception {
        savedBreakingNewsAlert("sync-alert", List.of("Headline"), true);

        UUID eventId = ingestBreakingNews("sync-" + UUID.randomUUID(), "Headline");

        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.PENDING);
        assertThat(deliveryRecordRepository.count()).isZero();
    }

    @Test
    void claimPersistsProcessingBeforePlanning() {
        UUID eventId = persistBreakingNews("Headline");

        assertThat(eventClaimService.claimNextPendingEvent()).contains(eventId);
        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.PROCESSING);
    }

    @Test
    void noMatchingAlertsCompletesWithoutDeliveries() throws Exception {
        UUID eventId = ingestBreakingNews("none-" + UUID.randomUUID(), "Headline");

        assertThat(orchestrator.processOne()).isTrue();

        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);
        assertThat(deliveryRecordRepository.count()).isZero();
    }

    @Test
    void emailOnlySlackOnlyAndCombinedChannels() throws Exception {
        Alert emailOnly = savedMarketAlert("email-only", "AAPL", null, "ops@example.com", false);
        Alert slackOnly = savedMarketAlert("slack-only", "AAPL", null, null, true);
        Alert combined = savedMarketAlert("both", "AAPL", null, "both@example.com", true);

        UUID eventId = ingestMarket("channels-" + UUID.randomUUID(), "AAPL", 5.0);

        orchestrator.processOne();

        List<DeliveryRecord> deliveries = deliveryRecordRepository.findByEvent_Id(eventId);
        assertThat(deliveries).hasSize(4);
        assertThat(deliveries)
                .extracting(DeliveryRecord::getChannel)
                .containsExactlyInAnyOrder(
                        DeliveryChannel.EMAIL,
                        DeliveryChannel.SLACK,
                        DeliveryChannel.EMAIL,
                        DeliveryChannel.SLACK);
        assertThat(deliveries).allMatch(d -> d.getStatus() == DeliveryStatus.SIMULATED);
        assertThat(deliveries).allMatch(d -> d.getAttemptedAt() != null);

        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);
        assertThat(deliveries).filteredOn(d -> d.getAlertId().equals(emailOnly.getId())).hasSize(1);
        assertThat(deliveries).filteredOn(d -> d.getAlertId().equals(slackOnly.getId())).hasSize(1);
        assertThat(deliveries).filteredOn(d -> d.getAlertId().equals(combined.getId())).hasSize(2);
    }

    @Test
    void multipleMatchingAlertsProduceSeparateDeliveryRecords() throws Exception {
        savedBreakingNewsAlert("a1", List.of("flood"), true);
        savedBreakingNewsAlert("a2", List.of("flood"), true);
        UUID eventId = ingestBreakingNews("multi-" + UUID.randomUUID(), "Major flood warning");

        orchestrator.processOne();

        assertThat(deliveryRecordRepository.findByEvent_Id(eventId)).hasSize(2);
        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);
    }

    @Test
    void disabledAndNonMatchingAlertsProduceNoDeliveries() throws Exception {
        Alert disabled = savedBreakingNewsAlert("disabled", List.of("flood"), true);
        disabled.setEnabled(false);
        alertRepository.saveAndFlush(disabled);

        savedBreakingNewsAlert("other", List.of("crypto"), true);

        UUID eventId = ingestBreakingNews("filter-" + UUID.randomUUID(), "Major flood warning");
        orchestrator.processOne();

        assertThat(deliveryRecordRepository.findByEvent_Id(eventId)).isEmpty();
        assertThat(eventRecordRepository.findById(eventId).orElseThrow().getProcessingStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);
    }

    @Test
    void preservesHistoricalAlertIdAndName() throws Exception {
        Alert alert = savedBreakingNewsAlert("historic", List.of("quake"), true);
        UUID alertId = alert.getId();
        String alertName = alert.getName();

        UUID eventId = ingestBreakingNews("hist-" + UUID.randomUUID(), "Earthquake quake alert");
        orchestrator.processOne();

        alertRepository.deleteById(alertId);

        DeliveryRecord delivery = deliveryRecordRepository.findByEvent_Id(eventId).getFirst();
        assertThat(delivery.getAlertId()).isEqualTo(alertId);
        assertThat(delivery.getAlertName()).isEqualTo(alertName);
    }

    @Test
    void repeatedProcessingDoesNotDuplicateDeliveries() throws Exception {
        savedBreakingNewsAlert("dup", List.of("news"), true);
        UUID eventId = ingestBreakingNews("dup-" + UUID.randomUUID(), "Daily news");

        assertThat(orchestrator.processOne()).isTrue();
        assertThat(deliveryRecordRepository.countByEvent_Id(eventId)).isEqualTo(1);
        long afterFirst = deliveryRecordRepository.countByEvent_Id(eventId);

        assertThat(orchestrator.processOne()).isFalse();
        assertThat(deliveryRecordRepository.countByEvent_Id(eventId)).isEqualTo(afterFirst);
    }

    @Test
    void emailRecipientCapturedAtPlanningAndSurvivesAlertChanges() throws Exception {
        Alert alert = new Alert("mail", EventType.BREAKING_NEWS, true);
        alert.setKeywords(List.of("news"));
        alert.setEmailTo("original@example.com");
        alert.setSlackEnabled(false);
        alert = alertRepository.saveAndFlush(alert);

        UUID eventId = ingestBreakingNews("email-" + UUID.randomUUID(), "Daily news");
        orchestrator.processOne();

        DeliveryRecord delivery =
                deliveryRecordRepository.findByEvent_Id(eventId).stream()
                        .filter(d -> d.getChannel() == DeliveryChannel.EMAIL)
                        .findFirst()
                        .orElseThrow();
        assertThat(delivery.getEmailRecipient()).isEqualTo("original@example.com");

        alert.setEmailTo("changed@example.com");
        alertRepository.saveAndFlush(alert);
        alertRepository.deleteById(alert.getId());

        assertThat(deliveryRecordRepository.findById(delivery.getId()).orElseThrow().getEmailRecipient())
                .isEqualTo("original@example.com");
    }

    @Test
    void processingEventIsNotSelectedAgain() {
        UUID eventId = persistBreakingNews("Stuck");
        EventRecord event = eventRecordRepository.findById(eventId).orElseThrow();
        event.setProcessingStatus(ProcessingStatus.PROCESSING);
        eventRecordRepository.saveAndFlush(event);

        assertThat(eventClaimService.claimNextPendingEvent()).isEmpty();
        assertThat(orchestrator.processOne()).isFalse();
    }

    private Alert savedBreakingNewsAlert(String name, List<String> keywords, boolean slack) {
        Alert alert = new Alert(name, EventType.BREAKING_NEWS, true);
        alert.setKeywords(keywords);
        alert.setSlackEnabled(slack);
        return alertRepository.saveAndFlush(alert);
    }

    private Alert savedMarketAlert(
            String name, String symbol, Double minAbs, String emailTo, boolean slack) {
        Alert alert = new Alert(name, EventType.MARKET_MOVEMENT, true);
        alert.setCriteriaSymbol(symbol);
        alert.setMinAbsChangePercent(minAbs);
        alert.setEmailTo(emailTo);
        alert.setSlackEnabled(slack);
        return alertRepository.saveAndFlush(alert);
    }

    private UUID persistBreakingNews(String title) {
        var event =
                new com.eventalert.domain.EventRecord(
                        "wire",
                        UUID.randomUUID().toString(),
                        EventType.BREAKING_NEWS,
                        java.time.Instant.parse("2025-06-01T12:00:00Z"),
                        title,
                        ProcessingStatus.PENDING);
        return eventRecordRepository.saveAndFlush(event).getId();
    }

    private UUID ingestBreakingNews(String externalId, String title) throws Exception {
        String payload =
                """
                {
                  "source": "wire",
                  "externalId": "%s",
                  "eventType": "BREAKING_NEWS",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "%s"
                }
                """
                        .formatted(externalId, title);
        return ingest(payload);
    }

    private UUID ingestMarket(String externalId, String symbol, double changePercent) throws Exception {
        String payload =
                """
                {
                  "source": "feed",
                  "externalId": "%s",
                  "eventType": "MARKET_MOVEMENT",
                  "occurredAt": "2025-06-01T12:00:00Z",
                  "title": "Move",
                  "symbol": "%s",
                  "changePercent": %s
                }
                """
                        .formatted(externalId, symbol, changePercent);
        return ingest(payload);
    }

    private UUID ingest(String payload) throws Exception {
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
        return UUID.fromString(JsonPath.read(response, "$.id"));
    }
}