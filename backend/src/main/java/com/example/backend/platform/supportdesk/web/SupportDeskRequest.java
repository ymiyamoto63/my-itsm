package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.supportdesk.domain.SupportDeskDetails;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record SupportDeskRequest(
        @NotNull String key,
        @NotNull String name,
        @NotNull String description,
        @NotNull UUID departmentId) {

    SupportDeskDetails toDetails() {
        return new SupportDeskDetails(name, description, new DepartmentId(departmentId));
    }
}
