package com.example.backend.alerting.alert.domain;

import com.example.backend.platform.project.domain.ProjectKey;

public record DueEscalation(AlertId alert, ProjectKey project, int position, EscalationStep step) {}
