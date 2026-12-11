package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.EmailAddress;

public record CopyNotice(EmailAddress to, String subject, String body) {}
