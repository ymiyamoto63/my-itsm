package com.example.backend.platform.project.web;

import com.example.backend.platform.project.domain.ProjectDetails;
import jakarta.validation.constraints.NotNull;

record ProjectDetailsRequest(@NotNull String name, @NotNull String description) {

    ProjectDetails toDetails() {
        return new ProjectDetails(name, description);
    }
}
