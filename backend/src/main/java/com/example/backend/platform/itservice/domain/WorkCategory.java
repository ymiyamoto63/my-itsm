package com.example.backend.platform.itservice.domain;

public enum WorkCategory {
    SERVICE_REQUEST,
    INCIDENT,
    PROBLEM,
    CHANGE;

    public boolean isOfferedToCustomers() {
        return this != PROBLEM;
    }

    public boolean isRaisedByStaff() {
        return this == PROBLEM || this == CHANGE;
    }
}
