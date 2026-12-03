package com.eventalert.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validator;
import jakarta.validation.Validation;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.context.properties.ConfigurationPropertiesBindException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

class AppProcessingPropertiesValidationTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner().withUserConfiguration(PropertiesTestConfiguration.class);

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @ParameterizedTest
    @MethodSource("invalidProcessingValues")
    void rejectsInvalidProcessingProperties(long pollIntervalMs, int maxEventsPerPoll) {
        AppProcessingProperties properties = new AppProcessingProperties();
        properties.setPollIntervalMs(pollIntervalMs);
        properties.setMaxEventsPerPoll(maxEventsPerPoll);

        assertThat(validator.validate(properties)).isNotEmpty();

        contextRunner
                .withPropertyValues(
                        "app.processing.poll-interval-ms=" + pollIntervalMs,
                        "app.processing.max-events-per-poll=" + maxEventsPerPoll)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).isInstanceOf(ConfigurationPropertiesBindException.class);
                });
    }

    private static Stream<Arguments> invalidProcessingValues() {
        return Stream.of(
                Arguments.of(0L, 1),
                Arguments.of(-100L, 1),
                Arguments.of(1000L, 0),
                Arguments.of(1000L, -1));
    }

    @Configuration
    @EnableConfigurationProperties(AppProcessingProperties.class)
    @Validated
    static class PropertiesTestConfiguration {}
}