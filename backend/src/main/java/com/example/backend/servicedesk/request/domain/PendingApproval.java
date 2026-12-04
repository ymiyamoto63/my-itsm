package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import java.util.List;
import java.util.Optional;

public record PendingApproval(
        List<Participant> approvers,
        List<Participant> approvedBy,
        int needed,
        WorkflowStatus approved,
        WorkflowStatus declined) {

    public PendingApproval {
        approvers = List.copyOf(approvers);
        approvedBy = List.copyOf(approvedBy);
    }

    public boolean involves(User user) {
        return approvers.stream().anyMatch(approver -> approver.id().equals(user.id()));
    }

    public boolean awaits(User user) {
        return involves(user)
                && approvedBy.stream().noneMatch(approver -> approver.id().equals(user.id()));
    }

    public Optional<WorkflowStatus> outcome(ApprovalDecision decision) {
        return switch (decision) {
            case APPROVED -> approvedBy.size() + 1 >= needed ? Optional.of(approved) : Optional.empty();
            case DECLINED -> Optional.of(declined);
        };
    }
}
