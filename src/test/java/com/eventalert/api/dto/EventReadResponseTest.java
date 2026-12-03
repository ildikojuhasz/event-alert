package com.eventalert.api.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class EventReadResponseTest {

    @Test
    void earthquakeSummaryIsPreservedInReadDto() {
        EventRecord event =
                new EventRecord(
                        "usgs",
                        "eq-1",
                        EventType.EARTHQUAKE,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Quake",
                        ProcessingStatus.COMPLETED);
        event.setSummary("felt across region");
        event.setMagnitude(4.2);

        EventReadResponse dto = EventReadResponse.from(event);

        assertThat(dto.getSummary()).isEqualTo("felt across region");
        assertThat(dto.getMagnitude()).isEqualTo(4.2);
        assertThat(dto.getSymbol()).isNull();
        assertThat(dto.getChangePercent()).isNull();
    }

    @Test
    void omitsIncompatibleFieldsPerEventType() {
        EventRecord market =
                new EventRecord(
                        "feed",
                        "m-1",
                        EventType.MARKET_MOVEMENT,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Move",
                        ProcessingStatus.PENDING);
        market.setSymbol("AAPL");
        market.setChangePercent(-1.5);
        market.setSummary("daily move");

        EventReadResponse marketDto = EventReadResponse.from(market);
        assertThat(marketDto.getSummary()).isEqualTo("daily move");
        assertThat(marketDto.getSymbol()).isEqualTo("AAPL");
        assertThat(marketDto.getMagnitude()).isNull();

        EventRecord news =
                new EventRecord(
                        "wire",
                        "n-1",
                        EventType.BREAKING_NEWS,
                        Instant.parse("2025-06-01T12:00:00Z"),
                        "Headline",
                        ProcessingStatus.PENDING);
        news.setSummary("optional lead");

        EventReadResponse newsDto = EventReadResponse.from(news);
        assertThat(newsDto.getSummary()).isEqualTo("optional lead");
        assertThat(newsDto.getSymbol()).isNull();
        assertThat(newsDto.getChangePercent()).isNull();
        assertThat(newsDto.getMagnitude()).isNull();
    }
}