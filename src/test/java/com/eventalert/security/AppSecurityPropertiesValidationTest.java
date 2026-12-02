package com.eventalert.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.config.AppSecurityProperties;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.context.properties.ConfigurationPropertiesBindException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

class AppSecurityPropertiesValidationTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner().withUserConfiguration(PropertiesTestConfiguration.class);

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @ParameterizedTest
    @MethodSource("validCredentialSets")
    void bindsValidCredentials(String ingestKey, String username, String password) {
        contextRunner
                .withPropertyValues(
                        "app.security.ingest-api-key=" + ingestKey,
                        "app.security.operator-username=" + username,
                        "app.security.operator-password=" + password)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    AppSecurityProperties properties = context.getBean(AppSecurityProperties.class);
                    assertThat(properties.getIngestApiKey()).isEqualTo(ingestKey);
                    assertThat(properties.getOperatorUsername()).isEqualTo(username);
                    assertThat(properties.getOperatorPassword()).isEqualTo(password);
                });
    }

    @ParameterizedTest
    @MethodSource("invalidCredentialCases")
    void rejectsInvalidCredential(String field, String ingestKey, String username, String password) {
        AppSecurityProperties properties = new AppSecurityProperties();
        properties.setIngestApiKey(ingestKey);
        properties.setOperatorUsername(username);
        properties.setOperatorPassword(password);

        Set<ConstraintViolation<AppSecurityProperties>> violations = validator.validate(properties);
        assertThat(violations).extracting(v -> v.getPropertyPath().toString()).contains(field);

        contextRunner
                .withPropertyValues(
                        "app.security.ingest-api-key=" + ingestKey,
                        "app.security.operator-username=" + username,
                        "app.security.operator-password=" + password)
                .run(context -> {
                    assertThat(context).hasFailed();
                    Throwable failure = context.getStartupFailure();
                    assertThat(failure).isInstanceOf(ConfigurationPropertiesBindException.class);
                });
    }

    private static Stream<Arguments> validCredentialSets() {
        return Stream.of(
                Arguments.of("ingest-key", "operator", "password"),
                Arguments.of("key-with-special-chars!@#", "op_user", "p@ss w0rd"));
    }

    private static Stream<Arguments> invalidCredentialCases() {
        String validIngest = "valid-ingest-key";
        String validUser = "test-operator";
        String validPassword = "test-operator-password";
        return Stream.of(
                Arguments.of("ingestApiKey", "", validUser, validPassword),
                Arguments.of("ingestApiKey", "   ", validUser, validPassword),
                Arguments.of("operatorUsername", validIngest, "", validPassword),
                Arguments.of("operatorUsername", validIngest, "\t", validPassword),
                Arguments.of("operatorPassword", validIngest, validUser, ""),
                Arguments.of("operatorPassword", validIngest, validUser, "  \n  "));
    }

    @Configuration
    @EnableConfigurationProperties(AppSecurityProperties.class)
    @Validated
    static class PropertiesTestConfiguration {}
}