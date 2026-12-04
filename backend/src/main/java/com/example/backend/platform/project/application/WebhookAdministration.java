package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.project.domain.RequestWebhook;
import com.example.backend.platform.project.domain.RequestWebhookId;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.platform.project.domain.WebhookRoute;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.SiteLinks;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class WebhookAdministration {

    public static final int MAX_WEBHOOKS = 10;
    static final int NAME_LIMIT = 100;

    private final ServiceProjects projects;
    private final RequestTypes requestTypes;
    private final RequestWebhooks webhooks;
    private final ApplicationEventPublisher events;
    private final SiteLinks site;

    public WebhookAdministration(
            ServiceProjects projects,
            RequestTypes requestTypes,
            RequestWebhooks webhooks,
            ApplicationEventPublisher events,
            SiteLinks site) {
        this.projects = projects;
        this.requestTypes = requestTypes;
        this.webhooks = webhooks;
        this.events = events;
        this.site = site;
    }

    @Transactional(readOnly = true)
    public List<RequestWebhook> list(ProjectKey key) {
        return webhooks.findByProject(project(key).id());
    }

    @Transactional
    public IssuedWebhook create(ProjectKey key, String name, RequestTypeId requestTypeId, User actor) {
        ServiceProject project = project(key);
        String label = Text.required(name, "name", NAME_LIMIT);
        RequestType type = requestTypes
                .find(project.id(), requestTypeId)
                .orElseThrow(() ->
                        new InvalidInputException("the request type for the webhook does not belong to this project"));
        if (webhooks.findByProject(project.id()).size() >= MAX_WEBHOOKS) {
            throw new InvalidInputException("a project has at most " + MAX_WEBHOOKS + " webhooks");
        }
        SecretToken secret = SecretToken.generate();
        RequestWebhook webhook = webhooks.insert(project.id(), label, type.id(), actor.id(), secret);
        events.publishEvent(new ProjectSettingChanged(
                actor,
                key,
                ProjectSetting.WEBHOOK_CREATED,
                null,
                List.of(new SettingChange("name", "", label), new SettingChange("requestType", "", type.name()))));
        return new IssuedWebhook(webhook, site.link("api/webhooks/" + secret.value()));
    }

    @Transactional
    public void delete(ProjectKey key, RequestWebhookId id, User actor) {
        RequestWebhook deleted = webhooks.delete(project(key).id(), id)
                .orElseThrow(() -> new NotFoundException("no webhook " + id.value()));
        events.publishEvent(new ProjectSettingChanged(
                actor,
                key,
                ProjectSetting.WEBHOOK_DELETED,
                null,
                List.of(new SettingChange("name", deleted.name(), ""))));
    }

    @Anyone
    @Transactional
    public Optional<WebhookRoute> receive(SecretToken presented) {
        return webhooks.receive(presented)
                .flatMap(target -> projects.findByKey(target.project())
                        .flatMap(project -> requestTypes
                                .find(project.id(), target.requestType())
                                .map(type -> new WebhookRoute(target.webhook(), project, type, target.reporter()))));
    }

    private ServiceProject project(ProjectKey key) {
        return projects.findByKey(key).orElseThrow(() -> new NotFoundException("no project " + key.value()));
    }
}
