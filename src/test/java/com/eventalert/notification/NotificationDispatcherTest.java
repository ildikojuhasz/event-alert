package com.eventalert.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eventalert.config.AppDeliveryProperties;
import com.eventalert.delivery.DeliveryMode;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationDispatcherTest {

    @Test
    void defaultModeIsSimulatedWithoutExplicitConfiguration() {
        NotificationDispatcher dispatcher =
                new NotificationDispatcher(new AppDeliveryProperties(), List.of(new TrackingChannel(DeliveryChannel.EMAIL)));

        NotificationAttemptResult result = dispatcher.dispatch(sampleCommand(DeliveryChannel.EMAIL));

        assertThat(result.status()).isEqualTo(DeliveryStatus.SIMULATED);
    }

    @Test
    void simulatedModeNeverCallsTransport() {
        TrackingChannel email = new TrackingChannel(DeliveryChannel.EMAIL);
        TrackingChannel slack = new TrackingChannel(DeliveryChannel.SLACK);
        AppDeliveryProperties properties = new AppDeliveryProperties();
        properties.setMode(DeliveryMode.SIMULATED);
        NotificationDispatcher dispatcher = new NotificationDispatcher(properties, List.of(email, slack));

        dispatcher.dispatch(sampleCommand(DeliveryChannel.EMAIL));
        dispatcher.dispatch(sampleCommand(DeliveryChannel.SLACK));

        assertThat(email.invocations).isZero();
        assertThat(slack.invocations).isZero();
    }

    @Test
    void realModeDelegatesToMatchingChannel() {
        TrackingChannel email = new TrackingChannel(DeliveryChannel.EMAIL);
        TrackingChannel slack = new TrackingChannel(DeliveryChannel.SLACK);
        AppDeliveryProperties properties = new AppDeliveryProperties();
        properties.setMode(DeliveryMode.REAL);
        NotificationDispatcher dispatcher = new NotificationDispatcher(properties, List.of(email, slack));

        dispatcher.dispatch(sampleCommand(DeliveryChannel.EMAIL));
        dispatcher.dispatch(sampleCommand(DeliveryChannel.SLACK));

        assertThat(email.invocations).isEqualTo(1);
        assertThat(slack.invocations).isEqualTo(1);
    }

    @Test
    void rejectsDuplicateChannelRegistration() {
        AppDeliveryProperties properties = new AppDeliveryProperties();
        assertThatThrownBy(() -> new NotificationDispatcher(properties, List.of(
                        new TrackingChannel(DeliveryChannel.EMAIL), new TrackingChannel(DeliveryChannel.EMAIL))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate");
    }

    @Test
    void missingChannelImplementationFailsFast() {
        AppDeliveryProperties properties = new AppDeliveryProperties();
        properties.setMode(DeliveryMode.REAL);
        NotificationDispatcher dispatcher = new NotificationDispatcher(properties, List.of());

        assertThatThrownBy(() -> dispatcher.dispatch(sampleCommand(DeliveryChannel.EMAIL)))
                .isInstanceOf(IllegalStateException.class);
    }

    private static DeliveryCommand sampleCommand(DeliveryChannel channel) {
        return new DeliveryCommand(
                UUID.randomUUID(),
                channel,
                "Alert",
                "ops@example.com",
                EventType.BREAKING_NEWS,
                "wire",
                Instant.parse("2025-06-01T12:00:00Z"),
                "Title",
                "Summary",
                null,
                null,
                null);
    }

    private static final class TrackingChannel implements NotificationChannel {
        private final DeliveryChannel channel;
        private int invocations;

        private TrackingChannel(DeliveryChannel channel) {
            this.channel = channel;
        }

        @Override
        public DeliveryChannel channel() {
            return channel;
        }

        @Override
        public NotificationAttemptResult send(DeliveryCommand command) {
            invocations++;
            return new NotificationAttemptResult(DeliveryStatus.SENT, null);
        }
    }
}