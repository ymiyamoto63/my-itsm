package com.example.backend.servicedesk.replytemplate.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplate;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateDraft;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateId;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ReplyTemplateLibrary {

    public static final int MAX_TEMPLATES = 200;

    private final ServiceProjects projects;
    private final ReplyTemplates templates;
    private final RequestChanges requests;

    public ReplyTemplateLibrary(ServiceProjects projects, ReplyTemplates templates, RequestChanges requests) {
        this.projects = projects;
        this.templates = templates;
        this.requests = requests;
    }

    @Transactional(readOnly = true)
    public List<ReplyTemplate> list(ProjectKey key) {
        return templates.findByProject(project(key));
    }

    @Transactional
    public ReplyTemplate create(ProjectKey key, ReplyTemplateDraft draft) {
        ProjectId project = project(key);
        if (templates.countByProject(project) >= MAX_TEMPLATES) {
            throw new InvalidInputException("a project has at most " + MAX_TEMPLATES + " reply templates");
        }
        return templates.insert(project, draft);
    }

    @Transactional
    public ReplyTemplate change(ProjectKey key, ReplyTemplateId id, ReplyTemplateDraft draft) {
        return templates.update(project(key), id, draft).orElseThrow(() -> missing(id));
    }

    @Transactional
    public void delete(ProjectKey key, ReplyTemplateId id) {
        if (!templates.delete(project(key), id)) {
            throw missing(id);
        }
    }

    @Transactional(readOnly = true)
    public List<RenderedTemplate> forRequest(User agent, RequestKey key) {
        ServiceRequest request = requests.get(key);
        return templates.findByProject(project(key.project())).stream()
                .map(template -> new RenderedTemplate(
                        template.id(), template.draft().name(), template.renderFor(request, Participant.of(agent))))
                .toList();
    }

    private ProjectId project(ProjectKey key) {
        return projects.findByKey(key)
                .orElseThrow(() -> new NotFoundException("no project " + key.value()))
                .id();
    }

    private static NotFoundException missing(ReplyTemplateId id) {
        return new NotFoundException("no reply template " + id.value());
    }
}
