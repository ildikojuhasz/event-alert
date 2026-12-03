package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.domain.Alert;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AlertMatcherTest {

    private AlertMatcher matcher;

    @BeforeEach
    void setUp() {
        matcher = new AlertMatcher();
    }

    @Test
    void disabledAlertDoesNotMatch() {
        Alert alert = breakingNewsAlert(true, List.of("news"));
        alert.setEnabled(false);
        EventRecord event = breakingNewsEvent("Daily news");

        assertThat(matcher.matches(event, alert)).isFalse();
    }

    @Test
    void mismatchedEventTypesDoNotMatch() {
        Alert alert = marketAlert(true, "AAPL", null);
        EventRecord event = breakingNewsEvent("AAPL rises");

        assertThat(matcher.matches(event, alert)).isFalse();
    }

    @Test
    void breakingNewsWithNoKeywordsMatchesAll() {
        Alert alert = breakingNewsAlert(true, List.of());
        EventRecord event = breakingNewsEvent("Anything");

        assertThat(matcher.matches(event, alert)).isTrue();
    }

    @Test
    void breakingNewsKeywordMatchesTitleCaseInsensitive() {
        Alert alert = breakingNewsAlert(true, List.of("WAR"));
        EventRecord event = breakingNewsEvent("End of cold war era");

        assertThat(matcher.matches(event, alert)).isTrue();
    }

    @Test
    void breakingNewsKeywordMatchesSummaryWhenPresent() {
        Alert alert = breakingNewsAlert(true, List.of("magnitude"));
        EventRecord event = breakingNewsEvent("Update");
        event.setSummary("Estimated magnitude revised");

        assertThat(matcher.matches(event, alert)).isTrue();
    }

    @Test
    void breakingNewsKeywordOrSemantics() {
        Alert alert = breakingNewsAlert(true, List.of("alpha", "beta"));
        EventRecord event = breakingNewsEvent("beta release");

        assertThat(matcher.matches(event, alert)).isTrue();
    }

    @Test
    void breakingNewsPartialWordMatch() {
        Alert alert = breakingNewsAlert(true, List.of("soft"));
        EventRecord event = breakingNewsEvent("New Microsoft software");

        assertThat(matcher.matches(event, alert)).isTrue();
    }

    @Test
    void breakingNewsDoesNotMatchAbsentKeyword() {
        Alert alert = breakingNewsAlert(true, List.of("crypto"));
        EventRecord event = breakingNewsEvent("Markets steady");

        assertThat(matcher.matches(event, alert)).isFalse();
    }

    @Test
    void marketMovementUnrestrictedCriteriaMatches() {
        Alert alert = marketAlert(true, null, null);
        EventRecord event = marketEvent("AAPL", 2.0);

        assertThat(matcher.matches(event, alert)).isTrue();
    }

    @Test
    void marketSymbolMustMatchExactly() {
        Alert alert = marketAlert(true, "AAPL", null);
        assertThat(matcher.matches(marketEvent("AAPL", 1.0), alert)).isTrue();
        assertThat(matcher.matches(marketEvent("MSFT", 1.0), alert)).isFalse();
    }

    @Test
    void marketPositiveAndNegativeChangePercent() {
        Alert alert = marketAlert(true, null, 1.0);
        assertThat(matcher.matches(marketEvent("X", 1.5), alert)).isTrue();
        assertThat(matcher.matches(marketEvent("X", -2.0), alert)).isTrue();
        assertThat(matcher.matches(marketEvent("X", 0.5), alert)).isFalse();
    }

    @Test
    void marketZeroChangeAndZeroThreshold() {
        Alert alert = marketAlert(true, null, 0.0);

        assertThat(matcher.matches(marketEvent("X", 0.0), alert)).isTrue();
    }

    @Test
    void marketInclusiveThresholdBoundary() {
        Alert alert = marketAlert(true, null, 2.5);

        assertThat(matcher.matches(marketEvent("X", -2.5), alert)).isTrue();
        assertThat(matcher.matches(marketEvent("X", 2.49), alert)).isFalse();
    }

    @Test
    void marketRequiresBothCriteriaWhenConfigured() {
        Alert alert = marketAlert(true, "AAPL", 1.0);

        assertThat(matcher.matches(marketEvent("AAPL", 2.0), alert)).isTrue();
        assertThat(matcher.matches(marketEvent("MSFT", 2.0), alert)).isFalse();
        assertThat(matcher.matches(marketEvent("AAPL", 0.1), alert)).isFalse();
        assertThat(matcher.matches(marketEvent("MSFT", 0.1), alert)).isFalse();
    }

    @Test
    void earthquakeUnrestrictedMatchesAllOfType() {
        Alert alert = earthquakeAlert(true, null);
        EventRecord event = earthquakeEvent(0.1);

        assertThat(matcher.matches(event, alert)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
        "4.0, 4.0, true",
        "4.1, 4.0, true",
        "3.9, 4.0, false"
    })
    void earthquakeInclusiveMagnitudeThreshold(double eventMag, double minMag, boolean expected) {
        Alert alert = earthquakeAlert(true, minMag);
        EventRecord event = earthquakeEvent(eventMag);

        assertThat(matcher.matches(event, alert)).isEqualTo(expected);
    }

    @Test
    void earthquakeNegativeEventMagnitudeAgainstZeroThresholdDoesNotMatch() {
        Alert alert = earthquakeAlert(true, 0.0);

        assertThat(matcher.matches(earthquakeEvent(-0.5), alert)).isFalse();
    }

    @Test
    void earthquakeZeroEventMagnitudeAgainstZeroThresholdMatches() {
        Alert alert = earthquakeAlert(true, 0.0);

        assertThat(matcher.matches(earthquakeEvent(0.0), alert)).isTrue();
    }

    @Test
    void earthquakeNegativeEventMagnitudeWithNoThresholdMatches() {
        Alert alert = earthquakeAlert(true, null);

        assertThat(matcher.matches(earthquakeEvent(-0.5), alert)).isTrue();
    }

    @Test
    void returnsZeroOneOrManyMatches() {
        EventRecord event = marketEvent("AAPL", 3.0);
        Alert unrestricted = marketAlert(true, null, null);
        Alert symbolHit = marketAlert(true, "AAPL", null);
        Alert miss = marketAlert(true, "MSFT", null);

        assertThat(matcher.match(event, List.of())).isEmpty();
        assertThat(matcher.match(event, List.of(miss))).isEmpty();
        assertThat(matcher.match(event, List.of(symbolHit))).containsExactly(symbolHit);
        assertThat(matcher.match(event, List.of(unrestricted, symbolHit, miss)))
                .containsExactly(unrestricted, symbolHit);
    }

  private static Alert breakingNewsAlert(boolean slack, List<String> keywords) {
    Alert alert = new Alert("bn", EventType.BREAKING_NEWS, true);
    alert.setSlackEnabled(slack);
    alert.setKeywords(keywords);
    return alert;
  }

    private static Alert marketAlert(boolean slack, String symbol, Double minAbs) {
        Alert alert = new Alert("mkt", EventType.MARKET_MOVEMENT, true);
        alert.setSlackEnabled(slack);
        alert.setCriteriaSymbol(symbol);
        alert.setMinAbsChangePercent(minAbs);
        return alert;
    }

    private static Alert earthquakeAlert(boolean slack, Double minMagnitude) {
        Alert alert = new Alert("eq", EventType.EARTHQUAKE, true);
        alert.setSlackEnabled(slack);
        alert.setMinMagnitude(minMagnitude);
        return alert;
    }

    private static EventRecord breakingNewsEvent(String title) {
        return new EventRecord(
                "wire",
                "ext",
                EventType.BREAKING_NEWS,
                Instant.parse("2025-06-01T12:00:00Z"),
                title,
                ProcessingStatus.PENDING);
    }

    private static EventRecord marketEvent(String symbol, double changePercent) {
        EventRecord event =
                new EventRecord(
                        "feed",
                        "ext",
                        EventType.MARKET_MOVEMENT,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Move",
                        ProcessingStatus.PENDING);
        event.setSymbol(symbol);
        event.setChangePercent(changePercent);
        return event;
    }

    private static EventRecord earthquakeEvent(double magnitude) {
        EventRecord event =
                new EventRecord(
                        "usgs",
                        "ext",
                        EventType.EARTHQUAKE,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Quake",
                        ProcessingStatus.PENDING);
        event.setMagnitude(magnitude);
        return event;
    }
}