package com.example.backend.platform.workflow.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowDraft;

public interface ItServiceWorkflows {

    Workflow find(ItServiceKey itService);

    void save(ItServiceId itService, WorkflowDraft draft);
}
