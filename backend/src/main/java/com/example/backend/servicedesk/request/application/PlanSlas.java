package com.example.backend.servicedesk.request.application;

import com.example.backend.servicedesk.request.domain.PlanSla;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.Collection;
import java.util.Map;

public interface PlanSlas {

    Map<RequestId, PlanSla> findFor(Collection<RequestId> requests);
}
