package com.example.backend.platform.workflow.domain;

import java.util.List;

public record ApprovalStep(
        List<Approver> approvers, int needed, StatusId approved, StatusId declined, ApprovalScope scope) {

    public ApprovalStep {
        approvers = List.copyOf(approvers);
    }
}
