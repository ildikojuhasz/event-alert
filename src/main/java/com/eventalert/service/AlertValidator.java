package com.eventalert.service;

import com.eventalert.api.dto.AlertUpsertRequest;
import com.eventalert.domain.EventType;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class AlertValidator {

    public static final int MAX_NAME_LENGTH = 255;
    public static final int MAX_SYMBOL_LENGTH = 64;
    public static final int MAX_EMAIL_LENGTH = 320;
    public static final int MAX_KEYWORD_LENGTH = 255;

    public void validate(AlertUpsertRequest request) {
        List<String> errors = new ArrayList<>();
        if (request == null) {
            errors.add("Request body is required");
            throw new AlertValidationException(errors);
        }

        if (!request.isFieldPresent("name") || isBlank(request.getName())) {
            errors.add("name is required");
        } else if (request.getName().trim().length() > MAX_NAME_LENGTH) {
            errors.add("name must be at most " + MAX_NAME_LENGTH + " characters");
        }

        if (!request.isFieldPresent("enabled") || request.getEnabled() == null) {
            errors.add("enabled is required");
        }

        if (!request.isFieldPresent("eventType") || request.getEventType() == null) {
            errors.add("eventType is required");
        }

        if (!request.isFieldPresent("slackEnabled") || request.getSlackEnabled() == null) {
            errors.add("slackEnabled is required");
        }

        if (request.isFieldPresent("emailTo") && request.getEmailTo() != null) {
            validateEmailRecipient(request.getEmailTo().trim(), errors);
        }

        EventType eventType = request.getEventType();
        if (eventType != null) {
            validateCriteria(request, eventType, errors);
        }

        if (!errors.isEmpty()) {
            throw new AlertValidationException(errors);
        }

        boolean emailConfigured =
                request.isFieldPresent("emailTo")
                        && request.getEmailTo() != null
                        && !request.getEmailTo().isBlank();
        boolean slackConfigured = Boolean.TRUE.equals(request.getSlackEnabled());
        if (!emailConfigured && !slackConfigured) {
            throw new AlertValidationException(
                    List.of("At least one notification channel must be configured"));
        }
    }

    private static void validateEmailRecipient(String email, List<String> errors) {
        if (email.length() > MAX_EMAIL_LENGTH) {
            errors.add("emailTo must be at most " + MAX_EMAIL_LENGTH + " characters");
            return;
        }
        if (email.contains(",") || email.contains(";") || email.contains(" ") && !email.contains("@")) {
            errors.add("emailTo must be a single email address");
            return;
        }
        if (email.chars().anyMatch(Character::isISOControl)) {
            errors.add("emailTo must not contain control characters");
            return;
        }
        try {
            InternetAddress address = new InternetAddress(email, true);
            address.validate();
            if (!address.getAddress().equals(email)) {
                errors.add("emailTo must be a single email address without display names or groups");
            }
        } catch (AddressException ex) {
            errors.add("emailTo must be a valid email address");
        }
    }

    private static void validateCriteria(AlertUpsertRequest request, EventType eventType, List<String> errors) {
        rejectIfPresent(request, errors, "criteriaSymbol", EventType.BREAKING_NEWS);
        rejectIfPresent(request, errors, "minAbsChangePercent", EventType.BREAKING_NEWS);
        rejectIfPresent(request, errors, "minMagnitude", EventType.BREAKING_NEWS);

        rejectIfPresent(request, errors, "keywords", EventType.MARKET_MOVEMENT);
        rejectIfPresent(request, errors, "minMagnitude", EventType.MARKET_MOVEMENT);

        rejectIfPresent(request, errors, "keywords", EventType.EARTHQUAKE);
        rejectIfPresent(request, errors, "criteriaSymbol", EventType.EARTHQUAKE);
        rejectIfPresent(request, errors, "minAbsChangePercent", EventType.EARTHQUAKE);

        if (eventType == EventType.BREAKING_NEWS && request.isKeywordsPresent() && request.getKeywords() != null) {
            for (String keyword : request.getKeywords()) {
                if (keyword == null || keyword.isBlank()) {
                    errors.add("keywords must not contain null, empty, or whitespace-only elements");
                    break;
                }
                if (keyword.trim().length() > MAX_KEYWORD_LENGTH) {
                    errors.add("keywords must be at most " + MAX_KEYWORD_LENGTH + " characters after trimming");
                    break;
                }
            }
        }

        if (request.isFieldPresent("criteriaSymbol")) {
            String symbol = request.getCriteriaSymbol();
            if (symbol != null) {
                if (symbol.isEmpty()) {
                    errors.add("criteriaSymbol must not be empty");
                } else if (symbol.isBlank()) {
                    errors.add("criteriaSymbol must not be whitespace-only");
                } else {
                    String normalized = symbol.trim().toUpperCase(Locale.ROOT);
                    if (normalized.length() > MAX_SYMBOL_LENGTH) {
                        errors.add("criteriaSymbol must be at most " + MAX_SYMBOL_LENGTH + " characters");
                    }
                }
            }
        }

        validateOptionalThreshold(request, errors, "minAbsChangePercent", request.getMinAbsChangePercent());
        validateOptionalThreshold(request, errors, "minMagnitude", request.getMinMagnitude());
    }

    private static void rejectIfPresent(
            AlertUpsertRequest request, List<String> errors, String field, EventType incompatible) {
        if (request.getEventType() == incompatible && request.isFieldPresent(field)) {
            errors.add(field + " is not allowed for " + incompatible);
        }
    }

    private static void validateOptionalThreshold(
            AlertUpsertRequest request, List<String> errors, String field, Double value) {
        if (!request.isFieldPresent(field) || value == null) {
            return;
        }
        if (!Double.isFinite(value) || value < 0) {
            errors.add(field + " must be a finite non-negative number");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}