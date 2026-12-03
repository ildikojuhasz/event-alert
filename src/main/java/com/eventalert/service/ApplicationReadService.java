package com.eventalert.service;

import com.eventalert.api.dto.AlertResponse;
import com.eventalert.api.dto.DeliveryReadResponse;
import com.eventalert.api.dto.EventReadResponse;
import com.eventalert.repository.AlertRepository;
import com.eventalert.repository.DeliveryRecordRepository;
import com.eventalert.repository.EventRecordRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationReadService {

    private final EventRecordRepository eventRecordRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final AlertRepository alertRepository;

    public ApplicationReadService(
            EventRecordRepository eventRecordRepository,
            DeliveryRecordRepository deliveryRecordRepository,
            AlertRepository alertRepository) {
        this.eventRecordRepository = eventRecordRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.alertRepository = alertRepository;
    }

    @Transactional(readOnly = true)
    public List<EventReadResponse> listEvents() {
        return eventRecordRepository
                .findAll(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))).stream()
                .map(EventReadResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeliveryReadResponse> listDeliveries() {
        return deliveryRecordRepository
                .findAll(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))).stream()
                .map(DeliveryReadResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> listAlertsForAdmin() {
        return alertRepository.findAll(Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"))).stream()
                .map(AlertResponse::from)
                .toList();
    }
}