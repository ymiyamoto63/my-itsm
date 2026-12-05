package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.SupportDeskDetails;
import jakarta.validation.constraints.NotNull;

record SupportDeskDetailsRequest(
        @NotNull String name, @NotNull String description) {

    SupportDeskDetails toDetails() {
        return new SupportDeskDetails(name, description);
    }
}
