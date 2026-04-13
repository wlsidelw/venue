package com.codex.venuebooking.service;

import com.codex.venuebooking.domain.DiscountRule;
import com.codex.venuebooking.domain.Room;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import org.springframework.stereotype.Service;

@Service
// Calculates a reservation quote from room pricing rules and requested duration.
public class PricingService {

    public PriceQuote quote(Room room, int requestedMinutes) {
        // The minimum duration is always billable even when the request is shorter.
        int billableMinutes = Math.max(requestedMinutes, room.getMinimumMinutes());
        int additionalMinutes = Math.max(billableMinutes - room.getMinimumMinutes(), 0);
        int extraUnits = additionalMinutes == 0
            ? 0
            : (int) Math.ceil((double) additionalMinutes / room.getExtraUnitMinutes());

        BigDecimal extraCharge = room.getExtraUnitPrice().multiply(BigDecimal.valueOf(extraUnits));
        BigDecimal subtotal = room.getBasePrice().add(extraCharge);

        DiscountRule appliedRule = room.getDiscountRules().stream()
            .filter(rule -> billableMinutes >= rule.getMinimumMinutes())
            .max(Comparator.comparingInt(DiscountRule::getMinimumMinutes))
            .orElse(null);

        // If multiple rules match, apply the one for the highest threshold reached.
        BigDecimal discountAmount = appliedRule == null
            ? BigDecimal.ZERO
            : subtotal.multiply(BigDecimal.valueOf(appliedRule.getDiscountPercent()))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);

        BigDecimal totalAmount = subtotal.subtract(discountAmount);

        return new PriceQuote(
            requestedMinutes,
            billableMinutes,
            room.getBasePrice(),
            extraCharge,
            discountAmount,
            totalAmount,
            appliedRule == null ? null : appliedRule.getLabel());
    }

    public record PriceQuote(
        int requestedMinutes,
        int billableMinutes,
        BigDecimal baseCharge,
        BigDecimal extraCharge,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        String appliedDiscountLabel
    ) {
    }
}
