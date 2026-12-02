package com.eventalert.service;

import com.eventalert.api.dto.EventIngestRequest;
import com.eventalert.domain.EventType;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class EventIngestValidator {

    public static final int MAX_SOURCE_LENGTH = 255;
    public static final int MAX_EXTERNAL_ID_LENGTH = 255;
    public static final int MAX_TITLE_LENGTH = 1024;
    public static final int MAX_SUMMARY_LENGTH = 4096;
    public static final int MAX_SYMBOL_LENGTH = 64;

    public ValidationOutcome validate(EventIngestRequest request) {
        List<String> errors = new ArrayList<>();
        if (request == null) {
            errors.add("Request body is required");
            return new ValidationOutcome(null, null, errors);
        }

        EventType eventType = request.getEventType();
        if (!request.isFieldPresent("eventType") || eventType == null) {
            errors.add("eventType is required");
        }

        requireText(errors, request, "source", request.getSource(), MAX_SOURCE_LENGTH);
        requireText(errors, request, "externalId", request.getExternalId(), MAX_EXTERNAL_ID_LENGTH);
        requireText(errors, request, "title", request.getTitle(), MAX_TITLE_LENGTH);
        if (request.isFieldPresent("summary") && request.getSummary() != null) {
            requireMaxLength(errors, "summary", request.getSummary(), MAX_SUMMARY_LENGTH);
        }

        OffsetDateTime occurredAt = null;
        if (!request.isFieldPresent("occurredAt") || isBlank(request.getOccurredAt())) {
            errors.add("occurredAt is required");
        } else {
            try {
                occurredAt = OffsetDateTime.parse(request.getOccurredAt());
            } catch (DateTimeException ex) {
                errors.add("occurredAt must be a valid ISO-8601 timestamp with an explicit offset or Z");
            }
        }

        String normalizedSymbol = null;
        if (eventType != null) {
            validateTypeSpecificFields(request, eventType, errors);
            normalizedSymbol = normalizeSymbolIfPresent(request.getSymbol());
            if (normalizedSymbol != null && normalizedSymbol.length() > MAX_SYMBOL_LENGTH) {
                errors.add("symbol must be at most " + MAX_SYMBOL_LENGTH + " characters");
            }
        }

        return new ValidationOutcome(occurredAt, normalizedSymbol, errors);
    }

    private static void validateTypeSpecificFields(
            EventIngestRequest request, EventType eventType, List<String> errors) {
        switch (eventType) {
            case BREAKING_NEWS -> {
                rejectIfPresent(request, errors, "symbol");
                rejectIfPresent(request, errors, "changePercent");
                rejectIfPresent(request, errors, "magnitude");
            }
            case MARKET_MOVEMENT -> {
                rejectIfPresent(request, errors, "magnitude");
                requireText(errors, request, "symbol", request.getSymbol(), MAX_SYMBOL_LENGTH);
                requireFiniteNumber(errors, request, "changePercent", request.getChangePercent());
            }
            case EARTHQUAKE -> {
                rejectIfPresent(request, errors, "symbol");
                rejectIfPresent(request, errors, "changePercent");
                requireFiniteNumber(errors, request, "magnitude", request.getMagnitude());
            }
        }
    }

    private static void rejectIfPresent(EventIngestRequest request, List<String> errors, String field) {
        if (request.isFieldPresent(field)) {
            errors.add(field + " is not allowed for " + request.getEventType());
        }
    }

    private static void requireFiniteNumber(
            List<String> errors, EventIngestRequest request, String field, Double value) {
        if (!request.isFieldPresent(field) || value == null) {
            errors.add(field + " is required for " + request.getEventType());
            return;
        }
        if (!Double.isFinite(value)) {
            errors.add(field + " must be a finite number");
        }
    }

    private static void requireText(
            List<String> errors,
            EventIngestRequest request,
            String field,
            String value,
            int maxLength) {
        if (!request.isFieldPresent(field) || isBlank(value)) {
            errors.add(field + " is required");
            return;
        }
        requireMaxLength(errors, field, value.trim(), maxLength);
    }

    private static void requireMaxLength(List<String> errors, String field, String value, int maxLength) {
        if (value.length() > maxLength) {
            errors.add(field + " must be at most " + maxLength + " characters");
        }
    }

    private static String normalizeSymbolIfPresent(String symbol) {
        if (symbol == null) {
            return null;
        }
        return symbol.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record ValidationOutcome(
            OffsetDateTime occurredAt, String normalizedSymbol, List<String> errors) {

        public boolean isValid() {
            return errors.isEmpty();
        }
    }
}