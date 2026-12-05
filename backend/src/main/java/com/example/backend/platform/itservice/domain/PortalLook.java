package com.example.backend.platform.itservice.domain;

import com.example.backend.shared.domain.Text;

public record PortalLook(String greeting, PortalColor color) {

    public PortalLook {
        greeting = Text.optional(greeting, "greeting", 1000);
    }
}
