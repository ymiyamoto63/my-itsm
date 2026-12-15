package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;

/** The approver's side of a request. The approval feature implements it, so the request feature does not depend on it. */
public interface Approvals {

    List<ServiceRequest> awaiting(User approver);

    ServiceRequest decide(User approver, RequestKey key, ApprovalDecision decision);
}
