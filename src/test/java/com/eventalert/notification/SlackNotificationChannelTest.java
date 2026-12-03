package com.eventalert.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.eventalert.config.AppSlackProperties;
import com.eventalert.delivery.RealModeDeliveryGuard;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventType;
import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

class SlackNotificationChannelTest {

    private MockWebServer server;
    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    @Test
    void postsJsonPayloadSafely() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200));
        SlackNotificationChannel channel = channel(server.url("/services/T/B/X").toString());

        NotificationAttemptResult result = channel.send(sampleCommand("Hello <@U123> & everyone"));

        assertThat(result.status()).isEqualTo(DeliveryStatus.SENT);
        RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getHeader("Content-Type")).contains("application/json");
        String body = request.getBody().readUtf8();
        assertThat(body).contains("\"mrkdwn\":false");
        assertThat(body).contains("\"link_names\":false");
        assertThat(body).contains("Hello");
        assertThat(body).doesNotContain("<@U123>");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {400, 403, 429, 500})
    void httpErrorStatusesProduceControlledFailures(int status) {
        server.enqueue(new MockResponse().setResponseCode(status).setBody("secret=https://hooks.slack.com/token"));

        NotificationAttemptResult result =
                channel(server.url("/services/T/B/X").toString()).send(sampleCommand("Headline"));

        assertThat(result.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(result.sanitizedErrorMessage()).contains("HTTP " + status);
        assertThat(result.sanitizedErrorMessage()).doesNotContain("secret=");
        assertThat(result.sanitizedErrorMessage()).doesNotContain("hooks.slack.com");
    }

    @Test
    void timeoutProducesControlledFailure() {
        server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));

        NotificationAttemptResult result =
                channel(server.url("/services/T/B/X").toString()).send(sampleCommand("Headline"));

        assertThat(result.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(result.sanitizedErrorMessage()).isEqualTo(NotificationFailureDescriptions.SLACK_TIMEOUT);
    }

    private SlackNotificationChannel channel(String webhookUrl) {
        AppSlackProperties slack = new AppSlackProperties();
        slack.setWebhookUrl(webhookUrl);
        RealModeDeliveryGuard guard = mock(RealModeDeliveryGuard.class);
        when(guard.validateSlackForDelivery()).thenReturn(Optional.empty());
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(java.time.Duration.ofMillis(500));
        factory.setReadTimeout(java.time.Duration.ofMillis(500));
        RestClient client = RestClient.builder().requestFactory(factory).build();
        return new SlackNotificationChannel(client, slack, guard);
    }

    private static DeliveryCommand sampleCommand(String alertName) {
        return new DeliveryCommand(
                UUID.randomUUID(),
                DeliveryChannel.SLACK,
                alertName,
                null,
                EventType.BREAKING_NEWS,
                "wire",
                Instant.parse("2025-06-01T12:00:00Z"),
                "Headline",
                "Summary",
                null,
                null,
                null);
    }
}