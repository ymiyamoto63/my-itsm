package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.shared.domain.Text;

public record ServiceOptionDraft(String name, String description) {

    public static final int NAME_LIMIT = 100;
    public static final int DESCRIPTION_LIMIT = 1_000;

    public ServiceOptionDraft {
        name = Text.required(name, "name", NAME_LIMIT);
        description = Text.optional(description, "description", DESCRIPTION_LIMIT);
    }
}
