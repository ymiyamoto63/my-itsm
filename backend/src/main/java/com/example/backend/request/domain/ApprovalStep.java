package com.example.backend.request.domain;

import java.util.List;

public record ApprovalStep(List<Approver> approvers, StatusId approved, StatusId declined) {

    public ApprovalStep {
        approvers = List.copyOf(approvers);
    }
}
