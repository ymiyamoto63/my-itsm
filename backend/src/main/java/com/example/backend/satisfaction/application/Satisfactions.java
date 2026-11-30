package com.example.backend.satisfaction.application;

import com.example.backend.request.domain.RequestId;
import com.example.backend.satisfaction.domain.Satisfaction;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface Satisfactions {

    Optional<Satisfaction> find(RequestId request);

    Map<RequestId, Satisfaction> findByRequests(List<RequestId> requests);

    void save(RequestId request, Satisfaction satisfaction);
}
