package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.Participant;
import java.util.List;

public record ReplyApprovalRequested(ServiceRequest request, Activity reply, List<Participant> approvers) {

    public ReplyApprovalRequested {
        approvers = List.copyOf(approvers);
    }
}
