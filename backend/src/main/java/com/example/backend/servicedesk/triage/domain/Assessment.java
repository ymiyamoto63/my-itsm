package com.example.backend.servicedesk.triage.domain;

import com.example.backend.servicedesk.request.domain.Priority;

public record Assessment(ImpactLevel impact, Urgency urgency) {

    public Priority priority() {
        return switch (impact.weight() + urgency.weight()) {
            case 4 -> Priority.HIGHEST;
            case 3 -> Priority.HIGH;
            case 2 -> Priority.MEDIUM;
            case 1 -> Priority.LOW;
            default -> Priority.LOWEST;
        };
    }
}
