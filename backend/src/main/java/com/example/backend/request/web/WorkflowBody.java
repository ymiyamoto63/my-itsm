package com.example.backend.request.web;

import com.example.backend.request.domain.StatusCategory;
import com.example.backend.request.domain.StatusId;
import com.example.backend.request.domain.Workflow;
import com.example.backend.request.domain.WorkflowDraft;
import com.example.backend.request.domain.WorkflowStatus;
import jakarta.validation.constraints.NotNull;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

record WorkflowBody(
        @NotNull List<@NotNull Status> statuses,
        int initial,
        @NotNull List<@NotNull Transition> transitions) {

    record Status(
            @Nullable UUID id,
            @NotNull String name,
            @NotNull StatusCategory category) {}

    record Transition(int from, int to) {}

    static WorkflowBody of(Workflow workflow) {
        List<WorkflowStatus> statuses = workflow.statuses();
        List<StatusId> ids = statuses.stream().map(WorkflowStatus::id).toList();
        return new WorkflowBody(
                statuses.stream()
                        .map(status -> new Status(status.id().value(), status.name(), status.category()))
                        .toList(),
                ids.indexOf(workflow.initial()),
                workflow.transitions().stream()
                        .map(transition -> new Transition(ids.indexOf(transition.from()), ids.indexOf(transition.to())))
                        .sorted(Comparator.comparingInt(Transition::from).thenComparingInt(Transition::to))
                        .toList());
    }

    WorkflowDraft toDraft() {
        return new WorkflowDraft(
                statuses.stream()
                        .map(status -> new WorkflowDraft.StatusDraft(
                                status.id() == null ? null : new StatusId(status.id()),
                                status.name(),
                                status.category()))
                        .toList(),
                initial,
                transitions.stream()
                        .map(transition -> new WorkflowDraft.TransitionDraft(transition.from(), transition.to()))
                        .collect(Collectors.toCollection(HashSet::new)));
    }
}
