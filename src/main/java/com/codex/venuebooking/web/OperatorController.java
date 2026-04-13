package com.codex.venuebooking.web;

import com.codex.venuebooking.service.DashboardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
// Shows the platform-wide read-only dashboard for the operator role.
public class OperatorController {

    private final DashboardService dashboardService;

    public OperatorController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/ops/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("dashboard", dashboardService.operatorDashboard());
        return "ops/dashboard";
    }
}
