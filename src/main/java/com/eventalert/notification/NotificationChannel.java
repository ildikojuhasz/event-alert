package com.eventalert.notification;

import com.eventalert.domain.DeliveryChannel;

public interface NotificationChannel {

    DeliveryChannel channel();

    NotificationAttemptResult send(DeliveryCommand command);
}