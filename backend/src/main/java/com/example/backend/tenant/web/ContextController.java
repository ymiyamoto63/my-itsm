package com.example.backend.tenant.web;

import com.example.backend.tenant.application.CurrentTenant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ContextController {

    enum Kind {
        TENANT,
        PLATFORM
    }

    record ContextResponse(Kind kind) {}

    @GetMapping(TenantFilter.CONTEXT_PATH)
    ContextResponse context() {
        return new ContextResponse(CurrentTenant.get().isPresent() ? Kind.TENANT : Kind.PLATFORM);
    }
}
