package com.example.backend.platform.workflow.application;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowDraft;

public interface SupportDeskWorkflows {

    Workflow find(SupportDeskKey supportDesk);

    void save(SupportDeskId supportDesk, WorkflowDraft draft);
}
