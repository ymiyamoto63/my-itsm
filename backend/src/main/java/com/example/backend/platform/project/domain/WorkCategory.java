package com.example.backend.platform.project.domain;

public enum WorkCategory {
    SERVICE_REQUEST,
    INCIDENT,
    PROBLEM,
    CHANGE;

    public boolean isOfferedToCustomers() {
        return this != PROBLEM;
    }
}
