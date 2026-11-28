package com.example.backend.project.web;

import com.example.backend.project.domain.ServiceProject;
import java.util.UUID;

record ProjectResponse(UUID id, String key, String name, String description) {

    static ProjectResponse of(ServiceProject project) {
        return new ProjectResponse(
                project.id().value(),
                project.key().value(),
                project.details().name(),
                project.details().description());
    }
}
