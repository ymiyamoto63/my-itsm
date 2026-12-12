package com.example.backend.servicedesk.request.application;

import com.example.backend.servicedesk.request.domain.RequestId;

public interface ChangeRisks {

    boolean isHighRisk(RequestId change);
}
