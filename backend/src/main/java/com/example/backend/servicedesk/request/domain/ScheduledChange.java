package com.example.backend.servicedesk.request.domain;

import java.util.List;
import java.util.Objects;

public record ScheduledChange(ServiceRequest request, ChangePlan plan, List<RequestKey> overlaps) {

    public ScheduledChange {
        overlaps = List.copyOf(overlaps);
    }

    public static List<ScheduledChange> of(List<ServiceRequest> requests) {
        List<ServiceRequest> planned = requests.stream()
                .filter(request -> request.changePlan() != null)
                .toList();
        return planned.stream()
                .map(request -> {
                    ChangePlan plan = Objects.requireNonNull(request.changePlan());
                    return new ScheduledChange(
                            request,
                            plan,
                            planned.stream()
                                    .filter(other -> !other.key().equals(request.key())
                                            && plan.overlaps(Objects.requireNonNull(other.changePlan())))
                                    .map(ServiceRequest::key)
                                    .toList());
                })
                .toList();
    }
}
