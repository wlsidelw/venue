package com.codex.venuebooking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class DiscountRule {

    @Column(name = "minimum_minutes")
    private int minimumMinutes;

    @Column(name = "discount_percent")
    private int discountPercent;

    @Column(name = "rule_label")
    private String label;

    protected DiscountRule() {
    }

    public DiscountRule(int minimumMinutes, int discountPercent, String label) {
        this.minimumMinutes = minimumMinutes;
        this.discountPercent = discountPercent;
        this.label = label;
    }

    public int getMinimumMinutes() {
        return minimumMinutes;
    }

    public int getDiscountPercent() {
        return discountPercent;
    }

    public String getLabel() {
        return label;
    }
}

