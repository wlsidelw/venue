package com.codex.venuebooking.web;

import com.codex.venuebooking.service.DashboardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
// Serves the landing page with summary counts and featured rooms.
public class HomeController {

    private final DashboardService dashboardService;

    public HomeController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("snapshot", dashboardService.homeSnapshot());
        return "home";
    }
}
