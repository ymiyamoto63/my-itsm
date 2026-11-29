package com.example.backend.project.domain;

import com.example.backend.identity.domain.User;

public record ProjectCreated(ServiceProject project, User creator) {}
