package com.example.backend.servicedesk.intakeservice.application;

import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.servicedesk.intakeservice.domain.RecordedIntake;
import com.example.backend.servicedesk.request.domain.RequestId;

public interface IntakeServices {

    void record(RequestId request, ContractId contract);

    RecordedIntake find(RequestId request);
}
