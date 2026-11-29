package com.example.backend.notification.application;

import com.example.backend.notification.domain.CustomerEvent;
import com.example.backend.notification.domain.CustomerTemplates;
import com.example.backend.notification.domain.NoticeTemplate;
import com.example.backend.project.application.ServiceProjects;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class CustomerNoticeSettings {

    private final ServiceProjects projects;
    private final CustomerNoticeTemplates templates;

    public CustomerNoticeSettings(ServiceProjects projects, CustomerNoticeTemplates templates) {
        this.projects = projects;
        this.templates = templates;
    }

    @Transactional(readOnly = true)
    public CustomerTemplates of(ProjectKey project) {
        return templates.find(existing(project));
    }

    @Transactional
    public CustomerTemplates update(ProjectKey project, CustomerEvent event, NoticeTemplate template) {
        templates.save(existing(project), event, template.checkedFor(event));
        return templates.find(project);
    }

    @Transactional
    public CustomerTemplates reset(ProjectKey project, CustomerEvent event) {
        templates.reset(existing(project), event);
        return templates.find(project);
    }

    private ProjectKey existing(ProjectKey project) {
        return projects.findByKey(project)
                .map(found -> project)
                .orElseThrow(() -> new NotFoundException("no project " + project.value()));
    }
}
