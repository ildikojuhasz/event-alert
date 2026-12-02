package com.eventalert.service;

import com.eventalert.api.dto.AlertResponse;
import com.eventalert.api.dto.AlertUpsertRequest;
import com.eventalert.domain.Alert;
import com.eventalert.domain.EventType;
import com.eventalert.repository.AlertRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertService {

    private final AlertRepository alertRepository;
    private final AlertValidator alertValidator;

    public AlertService(AlertRepository alertRepository, AlertValidator alertValidator) {
        this.alertRepository = alertRepository;
        this.alertValidator = alertValidator;
    }

    @Transactional
    public AlertResponse create(AlertUpsertRequest request) {
        alertValidator.validate(request);
        Alert alert = new Alert(request.getName().trim(), request.getEventType(), request.getEnabled());
        applyConfiguration(alert, request);
        return AlertResponse.from(alertRepository.save(alert));
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> list() {
        return alertRepository.findAll().stream().map(AlertResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AlertResponse get(UUID id) {
        return AlertResponse.from(getExisting(id));
    }

    @Transactional
    public AlertResponse replace(UUID id, AlertUpsertRequest request) {
        alertValidator.validate(request);
        Alert alert = getExisting(id);
        alert.setName(request.getName().trim());
        alert.setEnabled(request.getEnabled());
        alert.setEventType(request.getEventType());
        applyConfiguration(alert, request);
        alert.markUpdated();
        return AlertResponse.from(alertRepository.save(alert));
    }

    @Transactional
    public void delete(UUID id) {
        if (!alertRepository.existsById(id)) {
            throw new AlertNotFoundException(id);
        }
        alertRepository.deleteById(id);
    }

    private Alert getExisting(UUID id) {
        return alertRepository.findById(id).orElseThrow(() -> new AlertNotFoundException(id));
    }

    private void applyConfiguration(Alert alert, AlertUpsertRequest request) {
        if (request.getEventType() == EventType.BREAKING_NEWS) {
            alert.setKeywords(normalizedKeywords(request));
            alert.setCriteriaSymbol(null);
            alert.setMinAbsChangePercent(null);
            alert.setMinMagnitude(null);
        } else if (request.getEventType() == EventType.MARKET_MOVEMENT) {
            alert.setKeywords(new ArrayList<>());
            alert.setCriteriaSymbol(normalizedMarketSymbol(request));
            alert.setMinAbsChangePercent(request.getMinAbsChangePercent());
            alert.setMinMagnitude(null);
        } else if (request.getEventType() == EventType.EARTHQUAKE) {
            alert.setKeywords(new ArrayList<>());
            alert.setCriteriaSymbol(null);
            alert.setMinAbsChangePercent(null);
            alert.setMinMagnitude(request.getMinMagnitude());
        }

        alert.setSlackEnabled(request.getSlackEnabled());
        if (request.isFieldPresent("emailTo") && request.getEmailTo() != null && !request.getEmailTo().isBlank()) {
            alert.setEmailTo(request.getEmailTo().trim());
        } else {
            alert.setEmailTo(null);
        }
    }

    private static List<String> normalizedKeywords(AlertUpsertRequest request) {
        if (!request.isKeywordsPresent() || request.getKeywords() == null) {
            return new ArrayList<>();
        }
        return request.getKeywords().stream().map(String::trim).toList();
    }

    private static String normalizedMarketSymbol(AlertUpsertRequest request) {
        if (!request.isFieldPresent("criteriaSymbol") || request.getCriteriaSymbol() == null) {
            return null;
        }
        return request.getCriteriaSymbol().trim().toUpperCase(Locale.ROOT);
    }
}