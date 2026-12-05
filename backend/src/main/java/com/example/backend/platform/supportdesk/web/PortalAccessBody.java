package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.supportdesk.domain.PortalAccess;
import jakarta.validation.constraints.NotNull;

record PortalAccessBody(@NotNull PortalAccess access) {}
