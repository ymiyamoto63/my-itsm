package com.example.backend.platform.workflow.domain;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record Workflow(
        List<WorkflowStatus> statuses,
        StatusId initial,
        Set<Transition> transitions,
        Map<StatusId, ApprovalStep> approvals) {

    public record Transition(StatusId from, StatusId to) {}

    public Workflow {
        statuses = List.copyOf(statuses);
        transitions = Set.copyOf(transitions);
        approvals = Map.copyOf(approvals);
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

    public WorkflowStatus status(StatusId id) {
        return statuses.stream()
                .filter(status -> status.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    public Optional<ApprovalStep> approvalAt(StatusId status) {
        return Optional.ofNullable(approvals.get(status));
    }
}
