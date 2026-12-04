package com.example.backend.servicedesk.intakeservice.application;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.Optional;

public interface IntakeServices {

    void record(RequestId request, RequestTypeId type);

    Optional<ItServiceId> find(RequestId request);
}
