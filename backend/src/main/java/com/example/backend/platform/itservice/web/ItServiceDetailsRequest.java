package com.example.backend.platform.itservice.web;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.itservice.domain.ItServiceDetails;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record ItServiceDetailsRequest(
        @NotNull String name,
        @NotNull String description,
        @NotNull UUID departmentId,
        @NotNull Boolean repliesNeedApproval) {

    ItServiceDetails toDetails() {
        return new ItServiceDetails(name, description, new DepartmentId(departmentId), repliesNeedApproval);
    }
}
