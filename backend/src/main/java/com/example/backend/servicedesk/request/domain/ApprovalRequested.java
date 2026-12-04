package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.Participant;
import java.util.List;

public record ApprovalRequested(ServiceRequest request, List<Participant> approvers) {

    public ApprovalRequested {
        approvers = List.copyOf(approvers);
    }
}
