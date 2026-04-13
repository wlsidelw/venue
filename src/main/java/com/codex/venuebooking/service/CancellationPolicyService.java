package com.codex.venuebooking.service;

import com.codex.venuebooking.config.BookingPolicyProperties;
import com.codex.venuebooking.domain.Reservation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

@Service
// Turns policy settings into a concrete cancellation/refund quote for a reservation.
public class CancellationPolicyService {

    private final BookingPolicyProperties properties;

    public CancellationPolicyService(BookingPolicyProperties properties) {
        this.properties = properties;
    }

    public CancellationQuote quote(Reservation reservation, LocalDateTime requestedAt) {
        // Free cancellation stays open until N minutes before the reservation start time.
        LocalDateTime freeCancelDeadline = reservation.getStartAt()
            .minusMinutes(properties.getFreeCancellationWindowMinutes());
        boolean lateCancellation = requestedAt.isAfter(freeCancelDeadline);

        // Late cancellations keep a percentage of the paid amount as a fee.
        BigDecimal feeAmount = lateCancellation
            ? reservation.getFinalAmount()
                .multiply(properties.getLateCancellationFeeRate())
                .setScale(0, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;
        BigDecimal refundableAmount = reservation.getFinalAmount().subtract(feeAmount);

        return new CancellationQuote(
            freeCancelDeadline,
            lateCancellation,
            feeAmount,
            refundableAmount);
    }

    public record CancellationQuote(
        LocalDateTime freeCancelDeadline,
        boolean lateCancellation,
        BigDecimal feeAmount,
        BigDecimal refundableAmount
    ) {
    }
}
