package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.UserId;

public record Notice(UserId recipient, String subject, String body) {}
