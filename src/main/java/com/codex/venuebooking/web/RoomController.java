package com.codex.venuebooking.web;

import com.codex.venuebooking.domain.Room;
import com.codex.venuebooking.repository.RoomRepository;
import com.codex.venuebooking.service.PricingService;
import com.codex.venuebooking.service.ReservationService;
import java.security.Principal;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
// Handles public room browsing and customer reservation submission from room detail pages.
public class RoomController {

    private final RoomRepository roomRepository;
    private final PricingService pricingService;
    private final ReservationService reservationService;

    public RoomController(
        RoomRepository roomRepository,
        PricingService pricingService,
        ReservationService reservationService
    ) {
        this.roomRepository = roomRepository;
        this.pricingService = pricingService;
        this.reservationService = reservationService;
    }

    @GetMapping("/rooms")
    public String rooms(Model model) {
        model.addAttribute("rooms", roomRepository.findAllByOrderByNameAsc());
        return "rooms/list";
    }

    @GetMapping("/rooms/{roomId}")
    public String roomDetail(
        @PathVariable Long roomId,
        @RequestParam(name = "durationMinutes", required = false) Integer durationMinutes,
        Model model
    ) {
        Room room = roomRepository.findById(roomId)
            .orElseThrow(() -> new IllegalArgumentException("공간 정보를 찾을 수 없습니다."));

        int requestedMinutes = durationMinutes == null ? room.getMinimumMinutes() : durationMinutes;
        model.addAttribute("room", room);
        // Show a price preview before the customer actually creates a reservation.
        model.addAttribute("quote", pricingService.quote(room, requestedMinutes));
        model.addAttribute(
            "suggestedStartAt",
            LocalDateTime.now().plusDays(1).withHour(19).withMinute(0).withSecond(0).withNano(0));
        return "rooms/detail";
    }

    @PostMapping("/rooms/{roomId}/reserve")
    public String reserve(
        @PathVariable Long roomId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
        @RequestParam int durationMinutes,
        Principal principal,
        RedirectAttributes redirectAttributes
    ) {
        try {
            // The controller only coordinates the web flow; business rules stay in ReservationService.
            reservationService.createReservation(roomId, principal.getName(), startAt, durationMinutes);
            redirectAttributes.addFlashAttribute("successMessage", "예약과 결제가 완료되었습니다.");
            return "redirect:/reservations/my";
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/rooms/" + roomId;
        }
    }
}
