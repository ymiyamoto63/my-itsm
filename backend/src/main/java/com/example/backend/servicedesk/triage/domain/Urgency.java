package com.example.backend.servicedesk.triage.domain;

public enum Urgency {
    HIGH(2),
    MEDIUM(1),
    LOW(0);

    private final int weight;

    Urgency(int weight) {
        this.weight = weight;
    }

    int weight() {
        return weight;
    }
}
