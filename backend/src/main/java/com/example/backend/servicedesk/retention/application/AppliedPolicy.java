package com.example.backend.servicedesk.retention.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.retention.domain.RetentionPolicy;

public record AppliedPolicy(RetentionPolicy policy, UserId setBy) {}
