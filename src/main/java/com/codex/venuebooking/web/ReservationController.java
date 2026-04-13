package com.codex.venuebooking.web;

import com.codex.venuebooking.domain.Reservation;
import com.codex.venuebooking.domain.ReservationStatus;
import com.codex.venuebooking.service.CancellationPolicyService;
import com.codex.venuebooking.service.ReservationService;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
// Customer self-service area for browsing personal reservations and cancelling them.
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping("/reservations/my")
    public String myReservations(Principal principal, Model model) {
        // The view model carries both the reservation and the current cancellation preview.
        List<ReservationRow> rows = reservationService.findReservationsForCustomer(principal.getName()).stream()
            .map(reservation -> new ReservationRow(
                reservation,
                reservationService.previewCancellation(reservation),
                reservation.getStatus() == ReservationStatus.CONFIRMED))
            .toList();

        model.addAttribute("reservationRows", rows);
        return "reservations/my";
    }

    @PostMapping("/reservations/{reservationId}/cancel")
    public String cancelReservation(
        @PathVariable Long reservationId,
        Principal principal,
        RedirectAttributes redirectAttributes
    ) {
        try {
            // The returned quote lets the UI tell the customer how much was refunded.
            CancellationPolicyService.CancellationQuote quote = reservationService.cancelReservation(
                reservationId,
                principal.getName());
            redirectAttributes.addFlashAttribute(
                "successMessage",
                "예약이 취소되었습니다. 환불 예정 금액: " + quote.refundableAmount() + "원");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/reservations/my";
    }

    public record ReservationRow(
        Reservation reservation,
        CancellationPolicyService.CancellationQuote cancellationQuote,
        boolean cancellable
    ) {
    }
}
