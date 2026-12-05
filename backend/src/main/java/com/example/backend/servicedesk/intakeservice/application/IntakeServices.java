package com.example.backend.servicedesk.intakeservice.application;

import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.servicedesk.intakeservice.domain.RecordedIntake;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface IntakeServices {

    void record(RequestId request, ItServiceId service, @Nullable ContractId contract);

    Optional<RecordedIntake> find(RequestId request);
}
