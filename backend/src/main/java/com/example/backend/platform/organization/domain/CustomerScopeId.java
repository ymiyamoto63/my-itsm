package com.example.backend.platform.organization.domain;

import java.util.UUID;

public record CustomerScopeId(CustomerScope.Kind kind, UUID id) {}
