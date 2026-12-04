package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerNoticeChanged;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class CustomerNoticeSettings {

    private final ServiceProjects projects;
    private final CustomerNoticeTemplates templates;
    private final ApplicationEventPublisher events;

    public CustomerNoticeSettings(
            ServiceProjects projects, CustomerNoticeTemplates templates, ApplicationEventPublisher events) {
        this.projects = projects;
        this.templates = templates;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public CustomerTemplates of(ProjectKey project) {
        return templates.find(existing(project));
    }

    @Transactional
    public CustomerTemplates update(ProjectKey project, CustomerEvent event, NoticeTemplate template, User actor) {
        NoticeTemplate before = templates.find(existing(project)).of(event);
        templates.save(project, event, template.checkedFor(event));
        record(actor, project, event, false, before, template);
        return templates.find(project);
    }

    @Transactional
    public CustomerTemplates reset(ProjectKey project, CustomerEvent event, User actor) {
        CustomerTemplates current = templates.find(existing(project));
        templates.reset(project, event);
        if (current.isCustomized(event)) {
            record(actor, project, event, true, current.of(event), event.standard());
        }
        return templates.find(project);
    }

    private void record(
            User actor,
            ProjectKey project,
            CustomerEvent event,
            boolean reset,
            NoticeTemplate before,
            NoticeTemplate after) {
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("enabled", String.valueOf(before.enabled()), String.valueOf(after.enabled())),
                new SettingChange("subject", before.subject(), after.subject()),
                new SettingChange("body", before.body(), after.body()));
        if (!changes.isEmpty()) {
            events.publishEvent(new CustomerNoticeChanged(actor, project, event, reset, changes));
        }
    }

    private ProjectKey existing(ProjectKey project) {
        return projects.findByKey(project)
                .map(found -> project)
                .orElseThrow(() -> new NotFoundException("no project " + project.value()));
    }
}
