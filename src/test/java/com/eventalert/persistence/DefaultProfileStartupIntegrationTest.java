package com.eventalert.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Path;

@SpringBootTest
class DefaultProfileStartupIntegrationTest {

    @TempDir
    static Path databaseDirectory;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:h2:file:" + databaseDirectory.resolve("eventalert-default") + ";DB_CLOSE_DELAY=-1");
        registry.add("app.security.ingest-api-key", () -> "test-ingest-key");
        registry.add("app.security.operator-username", () -> "test-operator");
        registry.add("app.security.operator-password", () -> "test-operator-password");
    }

    @Test
    void applicationStartsWithFlywayAndSchemaValidation() {
        // Context load is the assertion.
    }
}