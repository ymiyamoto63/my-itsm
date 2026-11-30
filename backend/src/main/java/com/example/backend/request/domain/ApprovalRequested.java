package com.example.backend.request.domain;

import com.example.backend.identity.domain.Participant;
import java.util.List;

public record ApprovalRequested(ServiceRequest request, List<Participant> approvers) {

    public ApprovalRequested {
        approvers = List.copyOf(approvers);
    }
}
