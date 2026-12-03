package com.eventalert.service;

import com.eventalert.config.AppProcessingProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.processing", name = "scheduler-enabled", havingValue = "true")
public class EventProcessorScheduler {

    private final EventProcessingOrchestrator orchestrator;

    public EventProcessorScheduler(EventProcessingOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @Scheduled(fixedDelayString = "${app.processing.poll-interval-ms:2000}")
    void pollPendingEvents() {
        orchestrator.processNextBatch();
    }
}