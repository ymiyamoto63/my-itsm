package com.example.backend.platform.itservice.web;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.itservice.domain.ItServiceDetails;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record ItServiceRequest(
        @NotNull String key,
        @NotNull String name,
        @NotNull String description,
        @NotNull UUID departmentId) {

    ItServiceDetails toDetails() {
        return new ItServiceDetails(name, description, new DepartmentId(departmentId));
    }
}
