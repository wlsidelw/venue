package com.codex.venuebooking.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", unique = true)
    private Reservation reservation;

    private BigDecimal amount;
    private BigDecimal refundedAmount;
    private String paymentMethod;
    private String externalReference;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    private LocalDateTime paidAt;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(
        Reservation reservation,
        BigDecimal amount,
        String paymentMethod,
        String externalReference,
        PaymentStatus status,
        LocalDateTime paidAt
    ) {
        this.reservation = reservation;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.externalReference = externalReference;
        this.status = status;
        this.paidAt = paidAt;
        this.refundedAmount = BigDecimal.ZERO;
    }

    public void applyRefund(BigDecimal refundedAmount) {
        this.refundedAmount = refundedAmount;
        this.status = refundedAmount.compareTo(amount) >= 0
            ? PaymentStatus.REFUNDED
            : PaymentStatus.PARTIALLY_REFUNDED;
    }

    public Long getId() {
        return id;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getRefundedAmount() {
        return refundedAmount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }
}

