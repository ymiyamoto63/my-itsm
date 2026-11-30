package com.example.backend.workflow.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.workflow.domain.Workflow;
import com.example.backend.workflow.domain.WorkflowDraft;

public interface ProjectWorkflows {

    Workflow find(ProjectKey project);

    void save(ProjectId project, WorkflowDraft draft);
}
