package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.workflow.domain.ApprovalStep;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.time.Instant;
import java.util.Set;

public interface RequestApprovals {

    void open(RequestId request, StatusId status, ApprovalStep step);

    void lock(RequestId request);

    Set<UserId> approversWhoMayDecide(RequestId request);

    void approve(RequestId request, UserId approver, UserId decidedBy, Instant at);

    void addApprover(RequestId request, UserId approver);

    void removeApprover(RequestId request, UserId approver);

    void close(RequestId request);
}
