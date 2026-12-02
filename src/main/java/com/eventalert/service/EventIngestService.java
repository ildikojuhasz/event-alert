package com.eventalert.service;

import com.eventalert.api.dto.EventIngestRequest;
import com.eventalert.api.dto.EventIngestResponse;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.EventRecordRepository;
import java.util.Locale;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventIngestService {

    static final String UK_EVENTS_SOURCE_EXTERNAL_ID = "UK_EVENTS_SOURCE_EXTERNAL_ID";

    private final EventRecordRepository eventRecordRepository;
    private final EventIngestValidator validator;

    public EventIngestService(EventRecordRepository eventRecordRepository, EventIngestValidator validator) {
        this.eventRecordRepository = eventRecordRepository;
        this.validator = validator;
    }

    @Transactional
    public EventIngestResponse ingest(EventIngestRequest request) {
        EventIngestValidator.ValidationOutcome validation = validator.validate(request);
        if (!validation.isValid()) {
            throw new EventIngestValidationException(validation.errors());
        }

        EventRecord event =
                new EventRecord(
                        request.getSource().trim(),
                        request.getExternalId().trim(),
                        request.getEventType(),
                        validation.occurredAt().toInstant(),
                        request.getTitle().trim(),
                        ProcessingStatus.PENDING);

        if (request.getSummary() != null && !request.getSummary().isBlank()) {
            event.setSummary(request.getSummary().trim());
        }

        if (request.getEventType() == EventType.MARKET_MOVEMENT) {
            event.setSymbol(validation.normalizedSymbol());
            event.setChangePercent(request.getChangePercent());
        } else if (request.getEventType() == EventType.EARTHQUAKE) {
            event.setMagnitude(request.getMagnitude());
        }

        try {
            eventRecordRepository.saveAndFlush(event);
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateEventViolation(ex)) {
                throw new DuplicateEventException();
            }
            throw ex;
        }

        return new EventIngestResponse(event.getId());
    }

    static boolean isDuplicateEventViolation(DataIntegrityViolationException ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof ConstraintViolationException constraintViolation) {
                String constraintName = constraintViolation.getConstraintName();
                if (isSourceExternalIdUniqueConstraint(constraintName)) {
                    return true;
                }
            }
            String message = current.getMessage();
            if (message != null && isSourceExternalIdUniqueConstraintMessage(message)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static boolean isSourceExternalIdUniqueConstraint(String constraintName) {
        if (constraintName == null) {
            return false;
        }
        return constraintName.toUpperCase(Locale.ROOT).contains(UK_EVENTS_SOURCE_EXTERNAL_ID);
    }

    private static boolean isSourceExternalIdUniqueConstraintMessage(String message) {
        return message.toUpperCase(Locale.ROOT).contains(UK_EVENTS_SOURCE_EXTERNAL_ID);
    }
}