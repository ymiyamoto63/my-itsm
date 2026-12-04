package com.example.backend.platform.project.domain;

import com.example.backend.shared.domain.Text;

public record ProjectDetails(String name, String description) {

    public ProjectDetails {
        name = Text.required(name, "name", 100);
        description = Text.optional(description, "description", 1000);
    }
}
