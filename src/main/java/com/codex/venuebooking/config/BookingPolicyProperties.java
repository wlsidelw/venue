package com.codex.venuebooking.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "booking")
// Holds business rules that the services read when calculating cancellation behavior.
public class BookingPolicyProperties {

    private int freeCancellationWindowMinutes = 60;
    private BigDecimal lateCancellationFeeRate = new BigDecimal("0.20");

    public int getFreeCancellationWindowMinutes() {
        return freeCancellationWindowMinutes;
    }

    public void setFreeCancellationWindowMinutes(int freeCancellationWindowMinutes) {
        this.freeCancellationWindowMinutes = freeCancellationWindowMinutes;
    }

    public BigDecimal getLateCancellationFeeRate() {
        return lateCancellationFeeRate;
    }

    public void setLateCancellationFeeRate(BigDecimal lateCancellationFeeRate) {
        this.lateCancellationFeeRate = lateCancellationFeeRate;
    }
}
