package com.eventalert.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.eventalert.config.AppMailProperties;
import com.eventalert.config.AppSlackProperties;
import com.eventalert.delivery.DeliveryMode;
import com.eventalert.config.AppDeliveryProperties;
import com.eventalert.delivery.RealModeDeliveryGuard;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventType;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.env.MockEnvironment;

class EmailNotificationChannelTest {

    @Test
    void sendsToCapturedRecipientWithConfiguredSenderAndSafeSubject() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage mimeMessage = new MimeMessage(Session.getDefaultInstance(new Properties()));
        org.mockito.Mockito.when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        EmailNotificationChannel channel = channel(mailSender, "ops@example.com");

        DeliveryCommand command = sampleCommand("ops@example.com", "Hello <script>@channel");
        NotificationAttemptResult result = channel.send(command);

        assertThat(result.status()).isEqualTo(DeliveryStatus.SENT);
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getAllRecipients()[0].toString()).contains("ops@example.com");
        assertThat(captor.getValue().getFrom()[0].toString()).contains("ops@example.com");
        assertThat(captor.getValue().getSubject()).isEqualTo("Event alert: Hello <script>@channel");
    }

    @Test
    void missingRecipientPreventsSending() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailNotificationChannel channel = channel(mailSender, "ops@example.com");

        NotificationAttemptResult result = channel.send(sampleCommand(null, "Headline"));

        assertThat(result.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(result.sanitizedErrorMessage()).isEqualTo(NotificationFailureDescriptions.MISSING_EMAIL_RECIPIENT);
        org.mockito.Mockito.verifyNoInteractions(mailSender);
    }

    @Test
    void smtpFailureProducesControlledFailure() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        org.mockito.Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getDefaultInstance(new Properties())));
        doThrow(new MailSendException("secret-server password=abc")).when(mailSender).send(any(MimeMessage.class));
        EmailNotificationChannel channel = channel(mailSender, "ops@example.com");

        NotificationAttemptResult result = channel.send(sampleCommand("dest@example.com", "Headline"));

        assertThat(result.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(result.sanitizedErrorMessage()).doesNotContain("password").doesNotContain("secret-server");
    }

    private static EmailNotificationChannel channel(JavaMailSender mailSender, String from) {
        AppMailProperties mail = new AppMailProperties();
        mail.setFrom(from);
        AppDeliveryProperties delivery = new AppDeliveryProperties();
        delivery.setMode(DeliveryMode.REAL);
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("spring.mail.host", "localhost");
        environment.setProperty("spring.mail.port", "2525");
        environment.setProperty("spring.mail.username", "user");
        environment.setProperty("spring.mail.password", "pass");
        environment.setProperty("spring.mail.properties.mail.smtp.auth", "true");
        RealModeDeliveryGuard guard = new RealModeDeliveryGuard(delivery, mail, new AppSlackProperties(), environment);
        return new EmailNotificationChannel(mailSender, mail, guard);
    }

    private static DeliveryCommand sampleCommand(String recipient, String alertName) {
        return new DeliveryCommand(
                UUID.randomUUID(),
                DeliveryChannel.EMAIL,
                alertName,
                recipient,
                EventType.MARKET_MOVEMENT,
                "feed",
                Instant.parse("2025-06-01T12:00:00Z"),
                "Move",
                "Summary line",
                "AAPL",
                -1.2,
                null);
    }
}