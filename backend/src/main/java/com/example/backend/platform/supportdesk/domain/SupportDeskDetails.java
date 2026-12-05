package com.example.backend.platform.supportdesk.domain;

import com.example.backend.shared.domain.Text;

public record SupportDeskDetails(String name, String description) {

    public SupportDeskDetails {
        name = Text.required(name, "name", 100);
        description = Text.optional(description, "description", 1000);
    }
}
