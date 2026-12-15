package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.Optional;

/**
 * Opens the approval of a status a request has just entered. The approval feature implements it, so the request
 * feature does not depend on it.
 */
public interface ApprovalGate {

    /**
     * Closes the approval of the status the request left and opens the one of {@code status}, if it has one.
     *
     * @return the status the request passes on to without waiting, or empty when it stays in {@code status}
     */
    Optional<StatusId> entered(ServiceRequest request, StatusId status);
}
