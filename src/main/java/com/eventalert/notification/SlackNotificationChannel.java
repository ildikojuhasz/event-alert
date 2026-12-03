package com.eventalert.notification;

import com.eventalert.config.AppSlackProperties;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.delivery.RealModeDeliveryGuard;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class SlackNotificationChannel implements NotificationChannel {

    private final RestClient slackRestClient;
    private final AppSlackProperties slackProperties;
    private final RealModeDeliveryGuard realModeDeliveryGuard;

    public SlackNotificationChannel(
            RestClient slackRestClient,
            AppSlackProperties slackProperties,
            RealModeDeliveryGuard realModeDeliveryGuard) {
        this.slackRestClient = slackRestClient;
        this.slackProperties = slackProperties;
        this.realModeDeliveryGuard = realModeDeliveryGuard;
    }

    @Override
    public DeliveryChannel channel() {
        return DeliveryChannel.SLACK;
    }

    @Override
    public NotificationAttemptResult send(DeliveryCommand command) {
        return realModeDeliveryGuard
                .validateSlackForDelivery()
                .map(NotificationAttemptResult::failed)
                .orElseGet(() -> sendWhenConfigured(command));
    }

    private NotificationAttemptResult sendWhenConfigured(DeliveryCommand command) {
        try {
            String json =
                    SlackWebhookPayloadBuilder.buildPayloadJson(
                            NotificationMessageFormatter.slackPlainText(command));
            var response =
                    slackRestClient
                            .post()
                            .uri(slackProperties.getWebhookUrl())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(json)
                            .retrieve()
                            .toBodilessEntity();
            if (response.getStatusCode().is2xxSuccessful()) {
                return new NotificationAttemptResult(DeliveryStatus.SENT, null);
            }
            return NotificationAttemptResult.failed(
                    NotificationFailureDescriptions.SLACK_HTTP_FAILURE
                            + " (HTTP "
                            + response.getStatusCode().value()
                            + ")");
        } catch (RestClientResponseException ex) {
            return NotificationAttemptResult.failed(
                    NotificationFailureDescriptions.SLACK_HTTP_FAILURE + " (HTTP " + ex.getStatusCode().value() + ")");
        } catch (ResourceAccessException ex) {
            return NotificationAttemptResult.failed(NotificationFailureDescriptions.SLACK_TIMEOUT);
        } catch (Exception ex) {
            return NotificationAttemptResult.failed(NotificationFailureDescriptions.SLACK_COMMUNICATION_FAILED);
        }
    }
}