package com.example.backend.servicedesk.sla.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.SlaClock;
import java.util.List;
import java.util.Map;

public record SlaReadings(List<String> metrics, Map<RequestKey, List<SlaClock>> clocks) {

    public SlaReadings {
        metrics = List.copyOf(metrics);
        clocks = Map.copyOf(clocks);
    }

    public List<SlaClock> of(RequestKey request) {
        return clocks.getOrDefault(request, List.of());
    }
}
