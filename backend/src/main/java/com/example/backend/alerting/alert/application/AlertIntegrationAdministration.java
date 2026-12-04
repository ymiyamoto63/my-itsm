package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.SiteLinks;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class AlertIntegrationAdministration {

    public static final int MAX_INTEGRATIONS = 10;
    static final int NAME_LIMIT = 100;

    private final ServiceProjects projects;
    private final AlertIntegrations integrations;
    private final ApplicationEventPublisher events;
    private final SiteLinks site;

    public AlertIntegrationAdministration(
            ServiceProjects projects,
            AlertIntegrations integrations,
            ApplicationEventPublisher events,
            SiteLinks site) {
        this.projects = projects;
        this.integrations = integrations;
        this.events = events;
        this.site = site;
    }

    @Transactional(readOnly = true)
    public List<AlertIntegration> list(ProjectKey key) {
        return integrations.findByProject(project(key).id());
    }

    @Transactional
    public IssuedIntegration create(ProjectKey key, String name, User actor) {
        ServiceProject project = project(key);
        String label = Text.required(name, "name", NAME_LIMIT);
        if (integrations.findByProject(project.id()).size() >= MAX_INTEGRATIONS) {
            throw new InvalidInputException("a project has at most " + MAX_INTEGRATIONS + " alert integrations");
        }
        SecretToken secret = SecretToken.generate();
        AlertIntegration integration = integrations.insert(project.id(), label, secret);
        events.publishEvent(new ProjectSettingChanged(
                actor,
                key,
                ProjectSetting.ALERT_INTEGRATION_CREATED,
                null,
                List.of(new SettingChange("name", "", label))));
        return new IssuedIntegration(integration, site.link("api/alert-intake/" + secret.value()));
    }

    @Transactional
    public void delete(ProjectKey key, AlertIntegrationId id, User actor) {
        AlertIntegration deleted = integrations
                .delete(project(key).id(), id)
                .orElseThrow(() -> new NotFoundException("no alert integration " + id.value()));
        events.publishEvent(new ProjectSettingChanged(
                actor,
                key,
                ProjectSetting.ALERT_INTEGRATION_DELETED,
                null,
                List.of(new SettingChange("name", deleted.name(), ""))));
    }

    private ServiceProject project(ProjectKey key) {
        return projects.findByKey(key).orElseThrow(() -> new NotFoundException("no project " + key.value()));
    }
}
