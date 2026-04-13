package com.codex.venuebooking.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    private String name;
    private int capacity;

    @Column(length = 1000)
    private String description;

    private int minimumMinutes;
    private BigDecimal basePrice;
    private int extraUnitMinutes;
    private BigDecimal extraUnitPrice;
    private int cleaningBufferMinutes;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "room_discount_rule", joinColumns = @JoinColumn(name = "room_id"))
    @OrderBy("minimumMinutes ASC")
    private List<DiscountRule> discountRules = new ArrayList<>();

    protected Room() {
    }

    public Room(
        Branch branch,
        String name,
        int capacity,
        String description,
        int minimumMinutes,
        BigDecimal basePrice,
        int extraUnitMinutes,
        BigDecimal extraUnitPrice,
        int cleaningBufferMinutes
    ) {
        this.branch = branch;
        this.name = name;
        this.capacity = capacity;
        this.description = description;
        this.minimumMinutes = minimumMinutes;
        this.basePrice = basePrice;
        this.extraUnitMinutes = extraUnitMinutes;
        this.extraUnitPrice = extraUnitPrice;
        this.cleaningBufferMinutes = cleaningBufferMinutes;
    }

    public void addDiscountRule(DiscountRule rule) {
        this.discountRules.add(rule);
    }

    public Long getId() {
        return id;
    }

    public Branch getBranch() {
        return branch;
    }

    public String getName() {
        return name;
    }

    public int getCapacity() {
        return capacity;
    }

    public String getDescription() {
        return description;
    }

    public int getMinimumMinutes() {
        return minimumMinutes;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public int getExtraUnitMinutes() {
        return extraUnitMinutes;
    }

    public BigDecimal getExtraUnitPrice() {
        return extraUnitPrice;
    }

    public int getCleaningBufferMinutes() {
        return cleaningBufferMinutes;
    }

    public List<DiscountRule> getDiscountRules() {
        return discountRules;
    }
}

