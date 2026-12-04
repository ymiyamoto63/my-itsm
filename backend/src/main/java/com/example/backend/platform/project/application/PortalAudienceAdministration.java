package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class PortalAudienceAdministration {

    private final ProjectAdministration projects;
    private final PortalAudiences audiences;
    private final ApplicationEventPublisher events;

    public PortalAudienceAdministration(
            ProjectAdministration projects, PortalAudiences audiences, ApplicationEventPublisher events) {
        this.projects = projects;
        this.audiences = audiences;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PortalAccess get(ProjectKey key) {
        return audiences.find(projects.getProject(key).id());
    }

    @Transactional
    public PortalAccess update(ProjectKey key, PortalAccess access, User actor) {
        ServiceProject project = projects.getProject(key);
        PortalAccess before = audiences.find(project.id());
        if (before != access) {
            audiences.save(project.id(), access);
            events.publishEvent(new ProjectSettingChanged(
                    actor,
                    key,
                    ProjectSetting.PORTAL_ACCESS,
                    null,
                    List.of(new SettingChange("portalAccess", before.name(), access.name()))));
        }
        return access;
    }
}
