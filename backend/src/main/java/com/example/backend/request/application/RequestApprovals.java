package com.example.backend.request.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.RequestId;
import com.example.backend.workflow.domain.ApprovalStep;
import com.example.backend.workflow.domain.StatusId;
import java.time.Instant;

public interface RequestApprovals {

    void open(RequestId request, StatusId status, ApprovalStep step);

    void approve(RequestId request, UserId approver, Instant at);

    void close(RequestId request);
}
