package com.eventalert.api;

import com.eventalert.api.dto.EventReadResponse;
import com.eventalert.service.ApplicationReadService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events")
public class EventReadController {

    private final ApplicationReadService applicationReadService;

    public EventReadController(ApplicationReadService applicationReadService) {
        this.applicationReadService = applicationReadService;
    }

    @GetMapping
    public List<EventReadResponse> listEvents() {
        return applicationReadService.listEvents();
    }
}