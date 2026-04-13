package com.codex.venuebooking.service;

import com.codex.venuebooking.domain.Branch;
import com.codex.venuebooking.domain.DiscountRule;
import com.codex.venuebooking.domain.Room;
import java.math.BigDecimal;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PricingServiceTest {

    private final PricingService pricingService = new PricingService();

    @Test
    void quoteAddsExtraUnitsAndAppliesBestDiscountTier() {
        Room room = room();
        PricingService.PriceQuote quote = pricingService.quote(room, 120);

        assertEquals(new BigDecimal("20000"), quote.baseCharge());
        assertEquals(new BigDecimal("18000"), quote.extraCharge());
        assertEquals(new BigDecimal("3800"), quote.discountAmount());
        assertEquals(new BigDecimal("34200"), quote.totalAmount());
        assertEquals("2시간 이상 10% 할인", quote.appliedDiscountLabel());
    }

    @Test
    void quoteUsesMinimumMinutesWhenRequestIsTooShort() {
        Room room = room();
        PricingService.PriceQuote quote = pricingService.quote(room, 40);

        assertEquals(60, quote.billableMinutes());
        assertEquals(new BigDecimal("20000"), quote.totalAmount());
    }

    private Room room() {
        Branch branch = new Branch("테스트 지점", "서울", "02-0000-0000", LocalTime.of(9, 0), LocalTime.of(23, 0));
        Room room = new Room(
            branch,
            "Room A",
            4,
            "테스트 룸",
            60,
            new BigDecimal("20000"),
            10,
            new BigDecimal("3000"),
            10);
        room.addDiscountRule(new DiscountRule(120, 10, "2시간 이상 10% 할인"));
        room.addDiscountRule(new DiscountRule(180, 15, "3시간 이상 15% 할인"));
        return room;
    }
}

