package com.example.backend.request.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.Workflow;
import com.example.backend.request.domain.WorkflowDraft;

public interface ProjectWorkflows {

    Workflow find(ProjectKey project);

    void save(ProjectId project, WorkflowDraft draft);
}
