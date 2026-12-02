package com.eventalert.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class EventIngestServiceDuplicateDetectionTest {

    @Test
    void recognizesSourceExternalIdUniqueConstraint() {
        ConstraintViolationException cause =
                new ConstraintViolationException(
                        "uk", null, "uk_events_source_external_id");
        DataIntegrityViolationException ex = new DataIntegrityViolationException("dup", cause);

        assertThat(EventIngestService.isDuplicateEventViolation(ex)).isTrue();
    }

    @Test
    void doesNotClassifyUnrelatedConstraint() {
        ConstraintViolationException cause =
                new ConstraintViolationException("other", null, "fk_delivery_event");
        DataIntegrityViolationException ex = new DataIntegrityViolationException("other", cause);

        assertThat(EventIngestService.isDuplicateEventViolation(ex)).isFalse();
    }
}