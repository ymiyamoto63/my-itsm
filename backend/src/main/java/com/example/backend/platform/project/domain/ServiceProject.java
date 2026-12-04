package com.example.backend.platform.project.domain;

public record ServiceProject(ProjectId id, ProjectKey key, ProjectDetails details, PortalLook portal) {

    public ServiceProject withDetails(ProjectDetails changed) {
        return new ServiceProject(id, key, changed, portal);
    }

    public ServiceProject withPortal(PortalLook changed) {
        return new ServiceProject(id, key, details, changed);
    }
}
