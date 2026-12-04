package com.example.backend.servicedesk.triage.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.servicedesk.request.domain.Priority;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AssessmentTest {

    @ParameterizedTest
    @CsvSource({
        "HIGH, HIGH, HIGHEST",
        "HIGH, MEDIUM, HIGH",
        "HIGH, LOW, MEDIUM",
        "MEDIUM, HIGH, HIGH",
        "MEDIUM, MEDIUM, MEDIUM",
        "MEDIUM, LOW, LOW",
        "LOW, HIGH, MEDIUM",
        "LOW, MEDIUM, LOW",
        "LOW, LOW, LOWEST"
    })
    void thePriorityFollowsTheImpactAndUrgencyMatrix(ImpactLevel impact, Urgency urgency, Priority priority) {
        assertThat(new Assessment(impact, urgency).priority()).isEqualTo(priority);
    }
}
