package com.eventalert.notification;

import com.eventalert.config.AppDeliveryProperties;
import com.eventalert.delivery.DeliveryMode;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryStatus;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class NotificationDispatcher {

    private final AppDeliveryProperties deliveryProperties;
    private final Map<DeliveryChannel, NotificationChannel> channels;

    public NotificationDispatcher(AppDeliveryProperties deliveryProperties, List<NotificationChannel> channelList) {
        this.deliveryProperties = deliveryProperties;
        this.channels = new EnumMap<>(DeliveryChannel.class);
        for (NotificationChannel channel : channelList) {
            NotificationChannel previous = channels.put(channel.channel(), channel);
            if (previous != null) {
                throw new IllegalStateException("Duplicate notification channel registration: " + channel.channel());
            }
        }
    }

    public NotificationAttemptResult dispatch(DeliveryCommand command) {
        DeliveryMode mode = deliveryProperties.getMode();
        if (mode == null) {
            throw new IllegalStateException("Delivery mode is not configured");
        }
        if (mode == DeliveryMode.SIMULATED) {
            return new NotificationAttemptResult(DeliveryStatus.SIMULATED, null);
        }
        NotificationChannel channel = channels.get(command.channel());
        if (channel == null) {
            throw new IllegalStateException("Unsupported notification channel: " + command.channel());
        }
        return channel.send(command);
    }
}