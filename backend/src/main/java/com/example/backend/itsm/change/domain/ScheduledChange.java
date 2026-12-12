package com.example.backend.itsm.change.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public record ScheduledChange(ServiceRequest request, ChangePlan plan, List<RequestKey> overlaps) {

    public ScheduledChange {
        overlaps = List.copyOf(overlaps);
    }

    public static List<ScheduledChange> of(Map<RequestKey, ChangePlan> plans, List<ServiceRequest> shown) {
        Map<RequestKey, ServiceRequest> byKey =
                shown.stream().collect(Collectors.toMap(ServiceRequest::key, Function.identity()));
        List<RequestKey> keys =
                plans.keySet().stream().filter(byKey::containsKey).toList();
        return keys.stream()
                .map(key -> {
                    ChangePlan plan = Objects.requireNonNull(plans.get(key));
                    return new ScheduledChange(
                            Objects.requireNonNull(byKey.get(key)),
                            plan,
                            keys.stream()
                                    .filter(other -> !other.equals(key)
                                            && plan.overlaps(Objects.requireNonNull(plans.get(other))))
                                    .toList());
                })
                .toList();
    }
}
