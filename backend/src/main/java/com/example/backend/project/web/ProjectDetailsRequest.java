package com.example.backend.project.web;

import com.example.backend.project.domain.ProjectDetails;
import jakarta.validation.constraints.NotNull;

record ProjectDetailsRequest(@NotNull String name, @NotNull String description) {

    ProjectDetails toDetails() {
        return new ProjectDetails(name, description);
    }
}
