package com.example.backend.servicedesk.triage.domain;

public enum ImpactLevel {
    HIGH(2),
    MEDIUM(1),
    LOW(0);

    private final int weight;

    ImpactLevel(int weight) {
        this.weight = weight;
    }

    int weight() {
        return weight;
    }
}
