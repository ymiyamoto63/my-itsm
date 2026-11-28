package com.example.backend.request.application;

import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.Workflow;
import com.example.backend.request.domain.WorkflowDraft;
import com.example.backend.shared.application.AdminOnly;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class Workflows {

    private final ProjectAdministration projects;
    private final ProjectWorkflows workflows;

    public Workflows(ProjectAdministration projects, ProjectWorkflows workflows) {
        this.projects = projects;
        this.workflows = workflows;
    }

    @Transactional(readOnly = true)
    public Workflow get(ProjectKey key) {
        return workflows.find(projects.getProject(key).key());
    }

    @Transactional
    public Workflow update(ProjectKey key, WorkflowDraft draft) {
        workflows.save(projects.getProject(key).id(), draft);
        return workflows.find(key);
    }
}
