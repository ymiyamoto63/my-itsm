package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.shared.domain.Text;
import org.jspecify.annotations.Nullable;

public record ItServiceDraft(
        String name,
        String description,
        ServiceTier tier,
        @Nullable UserId owner,
        @Nullable ProjectKey helpDesk) {

    public static final int NAME_LIMIT = 100;
    public static final int DESCRIPTION_LIMIT = 2_000;

    public ItServiceDraft {
        name = Text.required(name, "name", NAME_LIMIT);
        description = Text.optional(description, "description", DESCRIPTION_LIMIT);
    }
}
