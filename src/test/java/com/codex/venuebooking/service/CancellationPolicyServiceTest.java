package com.codex.venuebooking.service;

import com.codex.venuebooking.config.BookingPolicyProperties;
import com.codex.venuebooking.domain.AppUser;
import com.codex.venuebooking.domain.Branch;
import com.codex.venuebooking.domain.Reservation;
import com.codex.venuebooking.domain.ReservationStatus;
import com.codex.venuebooking.domain.Room;
import com.codex.venuebooking.domain.UserRole;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CancellationPolicyServiceTest {

    @Test
    void appliesLateCancellationFeeWithinFreeWindow() {
        BookingPolicyProperties properties = new BookingPolicyProperties();
        CancellationPolicyService service = new CancellationPolicyService(properties);
        Reservation reservation = reservation(LocalDateTime.now().plusMinutes(30));

        CancellationPolicyService.CancellationQuote quote = service.quote(reservation, LocalDateTime.now());

        assertTrue(quote.lateCancellation());
        assertEquals(new BigDecimal("8000"), quote.feeAmount());
        assertEquals(new BigDecimal("32000"), quote.refundableAmount());
    }

    @Test
    void refundsFullAmountBeforeDeadline() {
        BookingPolicyProperties properties = new BookingPolicyProperties();
        CancellationPolicyService service = new CancellationPolicyService(properties);
        Reservation reservation = reservation(LocalDateTime.now().plusHours(3));

        CancellationPolicyService.CancellationQuote quote = service.quote(reservation, LocalDateTime.now());

        assertFalse(quote.lateCancellation());
        assertEquals(BigDecimal.ZERO, quote.feeAmount());
        assertEquals(new BigDecimal("40000"), quote.refundableAmount());
    }

    private Reservation reservation(LocalDateTime startAt) {
        Branch branch = new Branch("테스트 지점", "서울", "02-0000-0000", LocalTime.of(9, 0), LocalTime.of(23, 0));
        Room room = new Room(branch, "Room A", 4, "테스트 룸", 60, new BigDecimal("20000"), 10, new BigDecimal("3000"), 10);
        AppUser user = new AppUser("고객", "customer@example.com", "{noop}password", UserRole.CUSTOMER, null);
        return new Reservation(
            "RSV-TEST",
            user,
            room,
            startAt,
            startAt.plusMinutes(120),
            120,
            new BigDecimal("40000"),
            new BigDecimal("40000"),
            ReservationStatus.CONFIRMED,
            LocalDateTime.now());
    }
}
