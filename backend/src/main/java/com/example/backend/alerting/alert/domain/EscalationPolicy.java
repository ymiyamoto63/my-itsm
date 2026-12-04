package com.example.backend.alerting.alert.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.stream.IntStream;

public record EscalationPolicy(List<EscalationStep> steps) {

    public static final int MAX_STEPS = 5;

    public EscalationPolicy {
        steps = List.copyOf(steps);
        if (steps.size() > MAX_STEPS) {
            throw new InvalidInputException("an escalation has at most " + MAX_STEPS + " steps");
        }
        List<EscalationStep> ordered = steps;
        if (IntStream.range(1, ordered.size())
                .anyMatch(
                        i -> ordered.get(i).afterMinutes() <= ordered.get(i - 1).afterMinutes())) {
            throw new InvalidInputException("each escalation step must wait longer than the one before");
        }
    }
}
