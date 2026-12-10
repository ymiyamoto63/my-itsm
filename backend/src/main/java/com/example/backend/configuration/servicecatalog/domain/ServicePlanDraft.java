package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.shared.domain.Text;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public record ServicePlanDraft(
        String name,
        String description,
        Set<ServiceOptionId> options,
        @Nullable AvailabilityTarget availabilityTarget) {

    public static final int NAME_LIMIT = 100;
    public static final int DESCRIPTION_LIMIT = 1_000;

    public ServicePlanDraft {
        name = Text.required(name, "name", NAME_LIMIT);
        description = Text.optional(description, "description", DESCRIPTION_LIMIT);
        options = Set.copyOf(options);
    }

    public static ServicePlanDraft standard() {
        return new ServicePlanDraft("標準", "", Set.of(), null);
    }
}
