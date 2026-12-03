package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.domain.Alert;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.AlertRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class AlertMatchingIntegrationTest {

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private AlertMatchingService alertMatchingService;

    @BeforeEach
    void clean() {
        alertRepository.deleteAll();
    }

    @Test
    void repositoryBackedMatchingLoadsLazyKeywords() {
        Alert alert = new Alert("persisted", EventType.BREAKING_NEWS, true);
        alert.setSlackEnabled(true);
        alert.setKeywords(List.of("flood"));
        alertRepository.saveAndFlush(alert);

        EventRecord event =
                new EventRecord(
                        "wire",
                        "bn-1",
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Major flood warning",
                        ProcessingStatus.PENDING);

        List<Alert> matches = alertMatchingService.findMatchingAlerts(event);

        assertThat(matches).extracting(Alert::getId).containsExactly(alert.getId());
    }

    @Test
    void disabledPersistedAlertIsExcludedByQuery() {
        Alert disabled = new Alert("off", EventType.EARTHQUAKE, false);
        disabled.setSlackEnabled(true);
        alertRepository.saveAndFlush(disabled);

        EventRecord event =
                new EventRecord(
                        "usgs",
                        "eq-1",
                        EventType.EARTHQUAKE,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Quake",
                        ProcessingStatus.PENDING);
        event.setMagnitude(5.0);

        assertThat(alertMatchingService.findMatchingAlerts(event)).isEmpty();
    }
}