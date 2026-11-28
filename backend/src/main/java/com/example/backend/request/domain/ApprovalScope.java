package com.example.backend.request.domain;

public enum ApprovalScope {
    EVERY_REQUEST,
    HIGH_RISK_CHANGES;

    public boolean covers(ServiceRequest request) {
        return this == EVERY_REQUEST
                || (request.changePlan() != null && request.changePlan().risk() == ChangeRisk.HIGH);
    }
}
