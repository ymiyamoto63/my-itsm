package com.example.backend.alert.domain;

import com.example.backend.project.domain.ProjectKey;

public record DueEscalation(AlertId alert, ProjectKey project, int position, EscalationStep step) {}
