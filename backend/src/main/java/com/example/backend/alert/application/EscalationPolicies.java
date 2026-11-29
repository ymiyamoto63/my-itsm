package com.example.backend.alert.application;

import com.example.backend.alert.domain.EscalationPolicy;
import com.example.backend.project.domain.ProjectId;

public interface EscalationPolicies {

    EscalationPolicy find(ProjectId project);

    void save(ProjectId project, EscalationPolicy policy);
}
