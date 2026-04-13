package com.codex.venuebooking.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private AppUser customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private Room room;

    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private int totalMinutes;
    private BigDecimal quotedAmount;
    private BigDecimal finalAmount;
    private BigDecimal cancelFeeAmount;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    private LocalDateTime createdAt;
    private LocalDateTime cancelledAt;

    protected Reservation() {
    }

    public Reservation(
        String code,
        AppUser customer,
        Room room,
        LocalDateTime startAt,
        LocalDateTime endAt,
        int totalMinutes,
        BigDecimal quotedAmount,
        BigDecimal finalAmount,
        ReservationStatus status,
        LocalDateTime createdAt
    ) {
        this.code = code;
        this.customer = customer;
        this.room = room;
        this.startAt = startAt;
        this.endAt = endAt;
        this.totalMinutes = totalMinutes;
        this.quotedAmount = quotedAmount;
        this.finalAmount = finalAmount;
        this.status = status;
        this.createdAt = createdAt;
        this.cancelFeeAmount = BigDecimal.ZERO;
    }

    public void cancel(BigDecimal cancelFeeAmount, LocalDateTime cancelledAt) {
        this.status = ReservationStatus.CANCELLED;
        this.cancelFeeAmount = cancelFeeAmount;
        this.cancelledAt = cancelledAt;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public AppUser getCustomer() {
        return customer;
    }

    public Room getRoom() {
        return room;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public int getTotalMinutes() {
        return totalMinutes;
    }

    public BigDecimal getQuotedAmount() {
        return quotedAmount;
    }

    public BigDecimal getFinalAmount() {
        return finalAmount;
    }

    public BigDecimal getCancelFeeAmount() {
        return cancelFeeAmount;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }
}

