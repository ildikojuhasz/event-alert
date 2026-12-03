package com.eventalert.admin;

import com.eventalert.service.ApplicationReadService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminController {

    private final ApplicationReadService applicationReadService;

    public AdminController(ApplicationReadService applicationReadService) {
        this.applicationReadService = applicationReadService;
    }

    @GetMapping("/admin")
    public String admin(Model model) {
        model.addAttribute("alerts", applicationReadService.listAlertsForAdmin());
        model.addAttribute("events", applicationReadService.listEvents());
        model.addAttribute("deliveries", applicationReadService.listDeliveries());
        return "admin";
    }
}