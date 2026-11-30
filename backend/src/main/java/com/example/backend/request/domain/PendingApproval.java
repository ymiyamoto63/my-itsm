package com.example.backend.request.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.User;
import com.example.backend.workflow.domain.WorkflowStatus;
import java.util.List;

public record PendingApproval(List<Participant> approvers, WorkflowStatus approved, WorkflowStatus declined) {

    public PendingApproval {
        approvers = List.copyOf(approvers);
    }

    public boolean awaits(User user) {
        return approvers.stream().anyMatch(approver -> approver.id().equals(user.id()));
    }

    public WorkflowStatus outcome(ApprovalDecision decision) {
        return switch (decision) {
            case APPROVED -> approved;
            case DECLINED -> declined;
        };
    }
}
