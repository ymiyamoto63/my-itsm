package com.example.backend.workflow.domain;

import java.util.List;

public record ApprovalStep(List<Approver> approvers, StatusId approved, StatusId declined, ApprovalScope scope) {

    public ApprovalStep {
        approvers = List.copyOf(approvers);
    }
}
