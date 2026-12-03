package com.example.backend.alert.application;

import com.example.backend.alert.domain.AlertIntegration;
import com.example.backend.alert.domain.AlertIntegrationId;
import com.example.backend.identity.domain.SecretToken;
import com.example.backend.identity.domain.User;
import com.example.backend.project.application.ServiceProjects;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.ProjectSetting;
import com.example.backend.project.domain.ProjectSettingChanged;
import com.example.backend.project.domain.ServiceProject;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.serviceaccount.domain.ServiceAccount;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import com.example.backend.tenant.application.TenantSite;
import com.example.backend.tenant.domain.ServiceAccountId;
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
    private final TenantSite site;
    private final ServiceAccountSelection serviceAccounts;

    public AlertIntegrationAdministration(
            ServiceProjects projects,
            AlertIntegrations integrations,
            ApplicationEventPublisher events,
            TenantSite site,
            ServiceAccountSelection serviceAccounts) {
        this.projects = projects;
        this.integrations = integrations;
        this.events = events;
        this.site = site;
        this.serviceAccounts = serviceAccounts;
    }

    @Transactional(readOnly = true)
    public List<AlertIntegration> list(ProjectKey key) {
        return integrations.findByProject(project(key).id());
    }

    @Transactional
    public IssuedIntegration create(ProjectKey key, String name, ServiceAccountId serviceAccount, User actor) {
        ServiceProject project = project(key);
        String label = Text.required(name, "name", NAME_LIMIT);
        String serviceAccountName = serviceAccounts.choicesFor(actor).stream()
                .filter(account -> account.id().equals(serviceAccount))
                .findFirst()
                .map(ServiceAccount::name)
                .orElseThrow(() -> new InvalidInputException("no service account " + serviceAccount.value()));
        if (integrations.findByProject(project.id()).size() >= MAX_INTEGRATIONS) {
            throw new InvalidInputException("a project has at most " + MAX_INTEGRATIONS + " alert integrations");
        }
        SecretToken secret = SecretToken.generate();
        AlertIntegration integration = integrations.insert(project.id(), label, serviceAccount, secret);
        events.publishEvent(new ProjectSettingChanged(
                actor,
                key,
                ProjectSetting.ALERT_INTEGRATION_CREATED,
                null,
                List.of(
                        new SettingChange("name", "", label),
                        new SettingChange("serviceAccount", "", serviceAccountName))));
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
