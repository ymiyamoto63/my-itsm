package com.example.backend.project.web;

import com.example.backend.project.domain.PortalColor;
import com.example.backend.project.domain.ServiceProject;
import java.util.UUID;

record ProjectResponse(UUID id, String key, String name, String description, Portal portal) {

    record Portal(String greeting, PortalColor color) {}

    static ProjectResponse of(ServiceProject project) {
        return new ProjectResponse(
                project.id().value(),
                project.key().value(),
                project.details().name(),
                project.details().description(),
                new Portal(project.portal().greeting(), project.portal().color()));
    }
}
