package com.example.backend.itsm.maintenancewindow.domain;

import com.example.backend.platform.organization.domain.CustomerCompanyId;
import org.jspecify.annotations.Nullable;

public record AffectedCompany(
        CustomerCompanyId id,
        String name,
        MaintenanceWindows windows,
        @Nullable Boolean fits) {}
