package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.project.domain.ProjectKey;

public record HelpDesk(ProjectKey key, String name) {}
