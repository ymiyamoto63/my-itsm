package com.example.backend.request.application;

import com.example.backend.request.domain.RequestId;
import com.example.backend.workflow.domain.ApprovalStep;
import com.example.backend.workflow.domain.StatusId;

public interface RequestApprovals {

    void open(RequestId request, StatusId status, ApprovalStep step);

    void close(RequestId request);
}
