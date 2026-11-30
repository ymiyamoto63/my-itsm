package com.example.backend.affectedservice.application;

import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.servicecatalog.domain.ItServiceId;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface RequestServices {

    Set<ItServiceId> findServicesOf(RequestId request);

    void replace(RequestId request, Set<ItServiceId> services);

    List<RequestKey> findRequestsAffecting(ItServiceId service);

    Map<RequestKey, Set<ItServiceId>> findAll();
}
