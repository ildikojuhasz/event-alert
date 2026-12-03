package com.eventalert.service;

import com.eventalert.domain.Alert;
import com.eventalert.domain.EventRecord;
import com.eventalert.repository.AlertRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertMatchingService {

    private final AlertRepository alertRepository;
    private final AlertMatcher alertMatcher;

    public AlertMatchingService(AlertRepository alertRepository, AlertMatcher alertMatcher) {
        this.alertRepository = alertRepository;
        this.alertMatcher = alertMatcher;
    }

    @Transactional(readOnly = true)
    public List<Alert> findMatchingAlerts(EventRecord event) {
        List<Alert> candidates = alertRepository.findByEnabledTrueAndEventType(event.getEventType());
        return alertMatcher.match(event, candidates);
    }
}