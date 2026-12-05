package com.example.backend.configuration.servicecatalog.domain;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record ServiceOffering(List<ServicePlan> plans, List<ServiceOption> options) {

    public static final int MAX_PLANS = 10;
    public static final int MAX_OPTIONS = 20;

    public ServiceOffering {
        plans = List.copyOf(plans);
        options = List.copyOf(options);
    }

    public String lineup() {
        return plans.stream().map(plan -> plan.draft().name()).collect(Collectors.joining(" < "));
    }

    public String optionNames(Set<ServiceOptionId> chosen) {
        return options.stream()
                .filter(option -> chosen.contains(option.id()))
                .map(option -> option.draft().name())
                .collect(Collectors.joining("、"));
    }

    public boolean offers(Set<ServiceOptionId> chosen) {
        return options.stream()
                .map(ServiceOption::id)
                .collect(Collectors.toSet())
                .containsAll(chosen);
    }
}
