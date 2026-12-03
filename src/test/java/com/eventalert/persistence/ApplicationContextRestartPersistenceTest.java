package com.eventalert.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.EventAlertApplication;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.EventRecordRepository;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class ApplicationContextRestartPersistenceTest {

    @Test
    void persistedEventSurvivesContextCloseAndDatabaseReopen(@TempDir Path tempDir) {
        String jdbcUrl = "jdbc:h2:file:" + tempDir.resolve("restart-durability");
        String datasourceProperty = "--spring.datasource.url=" + jdbcUrl;
        UUID eventId;

        try (ConfigurableApplicationContext first = startContext(datasourceProperty)) {
            assertThat(jdbcUrlUsedByContext(first)).isEqualTo(jdbcUrl);

            EventRecordRepository repository = first.getBean(EventRecordRepository.class);
            EventRecord event = new EventRecord(
                    "sim",
                    UUID.randomUUID().toString(),
                    EventType.MARKET_MOVEMENT,
                    Instant.parse("2026-02-01T12:00:00Z"),
                    "Ticker moved",
                    ProcessingStatus.PENDING);
            event.setSymbol("AAPL");
            event.setChangePercent(-4.5);
            event = repository.saveAndFlush(event);
            eventId = event.getId();
        }

        try (ConfigurableApplicationContext second = startContext(datasourceProperty)) {
            assertThat(jdbcUrlUsedByContext(second)).isEqualTo(jdbcUrl);

            EventRecordRepository repository = second.getBean(EventRecordRepository.class);
            EventRecord loaded = repository.findById(eventId).orElseThrow();
            assertThat(loaded.getProcessingStatus()).isEqualTo(ProcessingStatus.PENDING);
            assertThat(loaded.getSymbol()).isEqualTo("AAPL");
            assertThat(loaded.getChangePercent()).isEqualTo(-4.5);
        }
    }

    private static ConfigurableApplicationContext startContext(String datasourceProperty) {
        return new SpringApplicationBuilder(EventAlertApplication.class)
                .run(
                        datasourceProperty,
                        "--app.security.ingest-api-key=test-ingest-key",
                        "--app.security.operator-username=test-operator",
                        "--app.security.operator-password=test-operator-password",
                        "--app.processing.scheduler-enabled=false",
                        "--server.port=0");
    }

    private static String jdbcUrlUsedByContext(ConfigurableApplicationContext context) {
        return context.getEnvironment().getProperty("spring.datasource.url");
    }
}