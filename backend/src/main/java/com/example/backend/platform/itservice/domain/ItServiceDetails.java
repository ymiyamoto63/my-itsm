package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.shared.domain.Text;

public record ItServiceDetails(String name, String description, DepartmentId department, boolean repliesNeedApproval) {

    public ItServiceDetails {
        name = Text.required(name, "name", 100);
        description = Text.optional(description, "description", 1000);
    }

    public ItServiceDetails(String name, String description, DepartmentId department) {
        this(name, description, department, false);
    }
}
