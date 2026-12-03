package com.eventalert.delivery;

import com.eventalert.config.AppDeliveryProperties;
import com.eventalert.config.AppMailProperties;
import com.eventalert.config.AppSlackProperties;
import com.eventalert.notification.NotificationFailureDescriptions;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class RealModeDeliveryGuard {

    private static final Set<String> ALLOWED_SLACK_HOSTS =
            Set.of("hooks.slack.com", "hooks.slack-gov.com", "slack.com", "da.slack-edge.com");

    private final AppDeliveryProperties deliveryProperties;
    private final AppMailProperties mailProperties;
    private final AppSlackProperties slackProperties;
    private final Environment environment;

    public RealModeDeliveryGuard(
            AppDeliveryProperties deliveryProperties,
            AppMailProperties mailProperties,
            AppSlackProperties slackProperties,
            Environment environment) {
        this.deliveryProperties = deliveryProperties;
        this.mailProperties = mailProperties;
        this.slackProperties = slackProperties;
        this.environment = environment;
    }

    public Optional<String> validateEmailForDelivery() {
        if (deliveryProperties.getMode() != DeliveryMode.REAL) {
            return Optional.empty();
        }
        if (!StringUtils.hasText(environment.getProperty("spring.mail.host"))) {
            return Optional.of(NotificationFailureDescriptions.MISSING_SMTP_HOST);
        }
        Integer port = environment.getProperty("spring.mail.port", Integer.class);
        if (port == null || port < 1 || port > 65535) {
            return Optional.of(NotificationFailureDescriptions.INVALID_SMTP_PORT);
        }
        if (!StringUtils.hasText(mailProperties.getFrom())) {
            return Optional.of(NotificationFailureDescriptions.MISSING_MAIL_FROM);
        }
        if (!isValidEmail(mailProperties.getFrom().trim())) {
            return Optional.of(NotificationFailureDescriptions.INVALID_MAIL_FROM);
        }
        if (smtpAuthEnabled() && (!StringUtils.hasText(environment.getProperty("spring.mail.username"))
                || !StringUtils.hasText(environment.getProperty("spring.mail.password")))) {
            return Optional.of(NotificationFailureDescriptions.MISSING_SMTP_CREDENTIALS);
        }
        return Optional.empty();
    }

    public Optional<String> validateSlackForDelivery() {
        if (deliveryProperties.getMode() != DeliveryMode.REAL) {
            return Optional.empty();
        }
        String webhookUrl = slackProperties.getWebhookUrl();
        if (!StringUtils.hasText(webhookUrl)) {
            return Optional.of(NotificationFailureDescriptions.MISSING_SLACK_WEBHOOK);
        }
        if (!isSupportedSlackWebhookUrl(webhookUrl.trim())) {
            return Optional.of(NotificationFailureDescriptions.INVALID_SLACK_WEBHOOK);
        }
        return Optional.empty();
    }

    private boolean smtpAuthEnabled() {
        return environment.getProperty("spring.mail.properties.mail.smtp.auth", Boolean.class, Boolean.TRUE);
    }

    private static boolean isValidEmail(String address) {
        try {
            InternetAddress parsed = new InternetAddress(address, true);
            return parsed.getAddress().equals(address);
        } catch (AddressException ex) {
            return false;
        }
    }

    static boolean isSupportedSlackWebhookUrl(String webhookUrl) {
        try {
            URI uri = URI.create(webhookUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme())) {
                return false;
            }
            String host = uri.getHost();
            if (host == null) {
                return false;
            }
            String normalizedHost = host.toLowerCase(Locale.ROOT);
            return ALLOWED_SLACK_HOSTS.contains(normalizedHost) || normalizedHost.endsWith(".slack.com");
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}