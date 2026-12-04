package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.platform.project.domain.ProjectId;

public interface EscalationPolicies {

    EscalationPolicy find(ProjectId project);

    void save(ProjectId project, EscalationPolicy policy);
}
