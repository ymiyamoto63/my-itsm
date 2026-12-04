package com.example.backend.servicedesk.slametric.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.Map;

public record CustomSlaReadings(List<String> metrics, Map<RequestKey, List<CustomSlaClock>> clocks) {

    public CustomSlaReadings {
        metrics = List.copyOf(metrics);
        clocks = Map.copyOf(clocks);
    }

    public List<CustomSlaClock> of(RequestKey request) {
        return clocks.getOrDefault(request, List.of());
    }
}
