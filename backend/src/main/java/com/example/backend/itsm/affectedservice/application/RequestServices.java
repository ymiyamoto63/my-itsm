package com.example.backend.itsm.affectedservice.application;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface RequestServices {

    Set<ItServiceId> findServicesOf(RequestId request);

    void replace(RequestId request, Set<ItServiceId> services);

    List<RequestKey> findRequestsAffecting(ItServiceId service);

    Map<RequestKey, Set<ItServiceId>> findAll();
}
