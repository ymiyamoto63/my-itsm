package com.example.backend.platform.project.domain;

import com.example.backend.platform.identity.domain.User;

public record ProjectCreated(ServiceProject project, User creator) {}
