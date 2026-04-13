package com.codex.venuebooking.web;

import com.codex.venuebooking.domain.ReservationStatus;
import com.codex.venuebooking.service.DashboardService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
// Branch admin entry points: overview and reservation management.
public class AdminController {

    private final DashboardService dashboardService;

    public AdminController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/admin/overview")
    public String overview(Principal principal, Model model) {
        model.addAttribute("dashboard", dashboardService.branchDashboard(principal.getName()));
        return "admin/dashboard";
    }

    @GetMapping({"/admin/dashboard", "/admin/reservations"})
    public String reservations(
        @RequestParam(name = "status", required = false) ReservationStatus status,
        @RequestParam(name = "keyword", required = false) String keyword,
        Principal principal,
        Model model
    ) {
        // The admin menu lands here first because this is the day-to-day work screen.
        model.addAttribute(
            "management",
            dashboardService.branchReservationManagement(principal.getName(), status, keyword)
        );
        model.addAttribute("statuses", ReservationStatus.values());
        return "admin/reservations-board";
    }
}
