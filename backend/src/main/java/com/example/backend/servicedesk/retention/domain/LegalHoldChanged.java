package com.example.backend.servicedesk.retention.domain;

import com.example.backend.platform.identity.domain.User;

public record LegalHoldChanged(User actor, boolean placed, String target) {}
