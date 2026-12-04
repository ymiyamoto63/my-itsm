package com.example.backend.platform.project.web;

import com.example.backend.platform.project.domain.PortalAccess;
import jakarta.validation.constraints.NotNull;

record PortalAccessBody(@NotNull PortalAccess access) {}
