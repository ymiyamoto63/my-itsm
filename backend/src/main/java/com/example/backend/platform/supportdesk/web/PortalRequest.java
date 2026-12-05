package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.PortalColor;
import com.example.backend.platform.supportdesk.domain.PortalLook;
import jakarta.validation.constraints.NotNull;

record PortalRequest(@NotNull String greeting, @NotNull PortalColor color) {

    PortalLook toLook() {
        return new PortalLook(greeting, color);
    }
}
