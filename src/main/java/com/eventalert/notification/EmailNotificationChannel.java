package com.eventalert.notification;

import com.eventalert.config.AppMailProperties;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.delivery.RealModeDeliveryGuard;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;

@Component
public class EmailNotificationChannel implements NotificationChannel {

    private final JavaMailSender mailSender;
    private final AppMailProperties mailProperties;
    private final RealModeDeliveryGuard realModeDeliveryGuard;

    public EmailNotificationChannel(
            JavaMailSender mailSender,
            AppMailProperties mailProperties,
            RealModeDeliveryGuard realModeDeliveryGuard) {
        this.mailSender = mailSender;
        this.mailProperties = mailProperties;
        this.realModeDeliveryGuard = realModeDeliveryGuard;
    }

    @Override
    public DeliveryChannel channel() {
        return DeliveryChannel.EMAIL;
    }

    @Override
    public NotificationAttemptResult send(DeliveryCommand command) {
        return realModeDeliveryGuard
                .validateEmailForDelivery()
                .map(NotificationAttemptResult::failed)
                .orElseGet(() -> sendWhenConfigured(command));
    }

    private NotificationAttemptResult sendWhenConfigured(DeliveryCommand command) {
        if (command.emailRecipient() == null || command.emailRecipient().isBlank()) {
            return NotificationAttemptResult.failed(NotificationFailureDescriptions.MISSING_EMAIL_RECIPIENT);
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setTo(command.emailRecipient());
            helper.setFrom(mailProperties.getFrom().trim());
            helper.setSubject(NotificationMessageFormatter.emailSubject(command.alertName()));
            helper.setText(NotificationMessageFormatter.emailBody(command), false);
            mailSender.send(message);
            return new NotificationAttemptResult(DeliveryStatus.SENT, null);
        } catch (AuthenticationFailedException ex) {
            return NotificationAttemptResult.failed(NotificationFailureDescriptions.SMTP_AUTHENTICATION_FAILED);
        } catch (MailSendException | ResourceAccessException ex) {
            return classifySmtpFailure(ex);
        } catch (Exception ex) {
            return NotificationAttemptResult.failed(NotificationFailureDescriptions.SMTP_COMMUNICATION_FAILED);
        }
    }

    private static NotificationAttemptResult classifySmtpFailure(Exception ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof AuthenticationFailedException) {
                return NotificationAttemptResult.failed(NotificationFailureDescriptions.SMTP_AUTHENTICATION_FAILED);
            }
            String message = current.getMessage();
            if (message != null && message.toLowerCase().contains("timeout")) {
                return NotificationAttemptResult.failed(NotificationFailureDescriptions.SMTP_TIMEOUT);
            }
            current = current.getCause();
        }
        return NotificationAttemptResult.failed(NotificationFailureDescriptions.SMTP_COMMUNICATION_FAILED);
    }
}