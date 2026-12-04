package com.example.backend.platform.project.web;

import com.example.backend.platform.project.domain.PortalColor;
import com.example.backend.platform.project.domain.PortalLook;
import jakarta.validation.constraints.NotNull;

record PortalRequest(@NotNull String greeting, @NotNull PortalColor color) {

    PortalLook toLook() {
        return new PortalLook(greeting, color);
    }
}
