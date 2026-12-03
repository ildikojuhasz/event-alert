package com.eventalert.api;

import com.eventalert.api.dto.DeliveryReadResponse;
import com.eventalert.service.ApplicationReadService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/deliveries")
public class DeliveryReadController {

    private final ApplicationReadService applicationReadService;

    public DeliveryReadController(ApplicationReadService applicationReadService) {
        this.applicationReadService = applicationReadService;
    }

    @GetMapping
    public List<DeliveryReadResponse> listDeliveries() {
        return applicationReadService.listDeliveries();
    }
}