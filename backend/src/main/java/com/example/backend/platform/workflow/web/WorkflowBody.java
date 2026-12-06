package com.example.backend.platform.workflow.web;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.workflow.domain.ApprovalScope;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowDraft;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

record WorkflowBody(
        @NotNull List<@NotNull @Valid Status> statuses,
        int initial,
        @NotNull List<@NotNull @Valid Transition> transitions) {

    record Status(
            @Nullable UUID id,
            @NotNull String name,
            @NotNull StatusCategory category,
            @Valid @Nullable Approval approval) {}

    record Approval(
            @NotNull List<@NotNull @Valid Approver> approvers,
            @Nullable Integer needed,
            int approved,
            int declined,
            @NotNull ApprovalScope scope) {

        WorkflowDraft.ApprovalDraft toDraft() {
            return new WorkflowDraft.ApprovalDraft(
                    approvers.stream()
                            .map(approver -> EmailAddress.parse(approver.email())
                                    .orElseThrow(() ->
                                            new InvalidInputException(approver.email() + " is not an email address")))
                            .toList(),
                    needed == null ? 1 : needed,
                    approved,
                    declined,
                    scope);
        }
    }

    record Approver(@NotNull String email, @Nullable String displayName) {}

    record Transition(int from, int to) {}

    static WorkflowBody of(Workflow workflow) {
        List<WorkflowStatus> statuses = workflow.statuses();
        List<StatusId> ids = statuses.stream().map(WorkflowStatus::id).toList();
        return new WorkflowBody(
                statuses.stream()
                        .map(status -> new Status(
                                status.id().value(),
                                status.name(),
                                status.category(),
                                workflow.approvalAt(status.id())
                                        .map(step -> new Approval(
                                                step.approvers().stream()
                                                        .map(approver -> new Approver(
                                                                approver.email().value(),
                                                                approver.participant()
                                                                        .displayName()))
                                                        .toList(),
                                                step.needed(),
                                                ids.indexOf(step.approved()),
                                                ids.indexOf(step.declined()),
                                                step.scope()))
                                        .orElse(null)))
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
                                status.category(),
                                status.approval() == null
                                        ? null
                                        : status.approval().toDraft()))
                        .toList(),
                initial,
                transitions.stream()
                        .map(transition -> new WorkflowDraft.TransitionDraft(transition.from(), transition.to()))
                        .collect(Collectors.toCollection(HashSet::new)));
    }
}
