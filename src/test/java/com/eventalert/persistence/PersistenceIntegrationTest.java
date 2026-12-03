package com.eventalert.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eventalert.domain.Alert;
import com.eventalert.domain.DeliveryChannel;
import com.eventalert.domain.DeliveryRecord;
import com.eventalert.domain.DeliveryStatus;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import com.eventalert.domain.ProcessingStatus;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
class PersistenceIntegrationTest {

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private EventRecordRepository eventRecordRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void cleanDatabase() {
        deliveryRecordRepository.deleteAll();
        eventRecordRepository.deleteAll();
        alertRepository.deleteAll();
    }

    @Test
    void flywayCreatesSchemaAndHibernateValidates() {
        assertThat(alertRepository.count()).isZero();
        assertThat(eventRecordRepository.count()).isZero();
    }

    @Test
    @Transactional
    void duplicateSourceAndExternalIdRejectedByDatabase() {
        EventRecord first = sampleEvent("guardian", "story-1");
        eventRecordRepository.saveAndFlush(first);

        EventRecord duplicate = sampleEvent("guardian", "story-1");

        assertThatThrownBy(() -> eventRecordRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    void alertDeletionPreservesDeliveryRecordWithOriginalAlertIdentity() {
        Alert alert = new Alert("Earthquake watch", EventType.EARTHQUAKE, true);
        alert.setEmailTo("ops@example.com");
        alert.setSlackEnabled(true);
        alert.setKeywords(List.of("quake", "tsunami"));
        alert = alertRepository.saveAndFlush(alert);
        UUID originalAlertId = alert.getId();
        String originalAlertName = alert.getName();

        EventRecord event = sampleEvent("usgs", "evt-100");
        event = eventRecordRepository.saveAndFlush(event);

        DeliveryRecord delivery =
                new DeliveryRecord(
                        event, alert, DeliveryChannel.EMAIL, DeliveryStatus.PENDING, alert.getEmailTo());
        delivery = deliveryRecordRepository.saveAndFlush(delivery);
        UUID deliveryId = delivery.getId();
        entityManager.clear();

        alertRepository.deleteById(originalAlertId);
        alertRepository.flush();

        assertThat(alertRepository.findById(originalAlertId)).isEmpty();

        DeliveryRecord persisted = deliveryRecordRepository.findById(deliveryId).orElseThrow();
        assertThat(persisted.getAlertId()).isEqualTo(originalAlertId);
        assertThat(persisted.getAlertName()).isEqualTo(originalAlertName);
        assertThat(deliveryRecordRepository.count()).isOne();
    }

    private static EventRecord sampleEvent(String source, String externalId) {
        return new EventRecord(
                source,
                externalId,
                EventType.BREAKING_NEWS,
                Instant.parse("2026-01-15T10:00:00Z"),
                "Sample headline",
                ProcessingStatus.PENDING);
    }
}