package com.example.backend.platform.workflow.application;

import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowDraft;

public interface ProjectWorkflows {

    Workflow find(ProjectKey project);

    void save(ProjectId project, WorkflowDraft draft);
}
