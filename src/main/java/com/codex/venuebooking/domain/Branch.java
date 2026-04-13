package com.codex.venuebooking.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalTime;

@Entity
public class Branch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String address;
    private String phone;
    private LocalTime operatingStart;
    private LocalTime operatingEnd;

    protected Branch() {
    }

    public Branch(String name, String address, String phone, LocalTime operatingStart, LocalTime operatingEnd) {
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.operatingStart = operatingStart;
        this.operatingEnd = operatingEnd;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getPhone() {
        return phone;
    }

    public LocalTime getOperatingStart() {
        return operatingStart;
    }

    public LocalTime getOperatingEnd() {
        return operatingEnd;
    }
}

