package com.example.backend.request.domain;

import java.util.List;
import java.util.Set;

public record Workflow(List<WorkflowStatus> statuses, StatusId initial, Set<Transition> transitions) {

    public record Transition(StatusId from, StatusId to) {}

    public Workflow {
        statuses = List.copyOf(statuses);
        transitions = Set.copyOf(transitions);
    }

    public WorkflowStatus initialStatus() {
        return statuses.stream()
                .filter(status -> status.id().equals(initial))
                .findFirst()
                .orElseThrow();
    }

    public WorkflowStatus resolution() {
        return statuses.stream()
                .filter(status -> status.category() == StatusCategory.RESOLVED)
                .findFirst()
                .orElseThrow();
    }
}
