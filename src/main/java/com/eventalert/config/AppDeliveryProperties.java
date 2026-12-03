package com.eventalert.config;

import com.eventalert.delivery.DeliveryMode;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.delivery")
@Validated
public class AppDeliveryProperties {

    @NotNull
    private DeliveryMode mode = DeliveryMode.SIMULATED;

    public DeliveryMode getMode() {
        return mode;
    }

    public void setMode(DeliveryMode mode) {
        this.mode = mode;
    }
}