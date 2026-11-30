package com.example.backend.workflow.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record ProjectProcessChanged(User actor, ProjectKey project, Part part, List<SettingChange> changes) {

    public enum Part {
        WORKFLOW,
        SLA_GOALS
    }
}
