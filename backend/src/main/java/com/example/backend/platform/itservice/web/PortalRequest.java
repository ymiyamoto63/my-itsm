package com.example.backend.platform.itservice.web;

import com.example.backend.platform.itservice.domain.PortalColor;
import com.example.backend.platform.itservice.domain.PortalLook;
import jakarta.validation.constraints.NotNull;

record PortalRequest(@NotNull String greeting, @NotNull PortalColor color) {

    PortalLook toLook() {
        return new PortalLook(greeting, color);
    }
}
