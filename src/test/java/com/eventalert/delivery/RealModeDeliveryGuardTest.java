package com.eventalert.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.eventalert.config.AppDeliveryProperties;
import com.eventalert.config.AppMailProperties;
import com.eventalert.config.AppSlackProperties;
import com.eventalert.notification.NotificationFailureDescriptions;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class RealModeDeliveryGuardTest {

    @Test
    void simulatedModeRequiresNoProviderConfiguration() {
        RealModeDeliveryGuard guard = guard(DeliveryMode.SIMULATED, null, null, null, null, null);

        assertThat(guard.validateEmailForDelivery()).isEmpty();
        assertThat(guard.validateSlackForDelivery()).isEmpty();
    }

    @Test
    void emailOnlyRealConfigurationDoesNotRequireSlack() {
        RealModeDeliveryGuard guard =
                guard(DeliveryMode.REAL, "localhost", 2525, "ops@example.com", "user", "pass");

        assertThat(guard.validateEmailForDelivery()).isEmpty();
        assertThat(guard.validateSlackForDelivery())
                .contains(NotificationFailureDescriptions.MISSING_SLACK_WEBHOOK);
    }

    @Test
    void slackOnlyRealConfigurationDoesNotRequireSmtp() {
        RealModeDeliveryGuard guard =
                guard(
                        DeliveryMode.REAL,
                        null,
                        null,
                        null,
                        null,
                        null,
                        "https://hooks.slack.com/services/T/B/X");

        assertThat(guard.validateEmailForDelivery()).contains(NotificationFailureDescriptions.MISSING_SMTP_HOST);
        assertThat(guard.validateSlackForDelivery()).isEmpty();
    }

    @Test
    void invalidConfigurationFieldsReturnControlledDescriptions() {
        RealModeDeliveryGuard missingHost =
                guard(DeliveryMode.REAL, null, 587, "ops@example.com", "user", "pass");
        assertThat(missingHost.validateEmailForDelivery()).contains(NotificationFailureDescriptions.MISSING_SMTP_HOST);

        RealModeDeliveryGuard badPort =
                guard(DeliveryMode.REAL, "localhost", 70000, "ops@example.com", "user", "pass");
        assertThat(badPort.validateEmailForDelivery()).contains(NotificationFailureDescriptions.INVALID_SMTP_PORT);

        RealModeDeliveryGuard badFrom = guard(DeliveryMode.REAL, "localhost", 2525, "not-an-email", "user", "pass");
        assertThat(badFrom.validateEmailForDelivery()).contains(NotificationFailureDescriptions.INVALID_MAIL_FROM);

        RealModeDeliveryGuard authMissing =
                guard(DeliveryMode.REAL, "localhost", 2525, "ops@example.com", null, null);
        assertThat(authMissing.validateEmailForDelivery()).contains(NotificationFailureDescriptions.MISSING_SMTP_CREDENTIALS);

        RealModeDeliveryGuard badWebhook =
                guard(DeliveryMode.REAL, null, null, null, null, null, "http://localhost/hook");
        assertThat(badWebhook.validateSlackForDelivery()).contains(NotificationFailureDescriptions.INVALID_SLACK_WEBHOOK);
    }

  @Test
  void supportedSlackWebhookValidation() {
    assertThat(RealModeDeliveryGuard.isSupportedSlackWebhookUrl("https://hooks.slack.com/services/T/B/X")).isTrue();
    assertThat(RealModeDeliveryGuard.isSupportedSlackWebhookUrl("http://hooks.slack.com/services/T/B/X")).isFalse();
  }

    private static RealModeDeliveryGuard guard(
            DeliveryMode mode,
            String mailHost,
            Integer mailPort,
            String mailFrom,
            String username,
            String password) {
        return guard(mode, mailHost, mailPort, mailFrom, username, password, null);
    }

    private static RealModeDeliveryGuard guard(
            DeliveryMode mode,
            String mailHost,
            Integer mailPort,
            String mailFrom,
            String username,
            String password,
            String webhookUrl) {
        AppDeliveryProperties delivery = new AppDeliveryProperties();
        delivery.setMode(mode);
        AppMailProperties mail = new AppMailProperties();
        if (mailFrom != null) {
            mail.setFrom(mailFrom);
        }
        AppSlackProperties slack = new AppSlackProperties();
        if (webhookUrl != null) {
            slack.setWebhookUrl(webhookUrl);
        }
        MockEnvironment environment = new MockEnvironment();
        if (mailHost != null) {
            environment.setProperty("spring.mail.host", mailHost);
        }
        if (mailPort != null) {
            environment.setProperty("spring.mail.port", String.valueOf(mailPort));
        }
        if (username != null) {
            environment.setProperty("spring.mail.username", username);
        }
        if (password != null) {
            environment.setProperty("spring.mail.password", password);
        }
        environment.setProperty("spring.mail.properties.mail.smtp.auth", "true");
        return new RealModeDeliveryGuard(delivery, mail, slack, environment);
    }
}