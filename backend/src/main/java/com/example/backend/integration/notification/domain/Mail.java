package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import org.jspecify.annotations.Nullable;

public record Mail(EmailAddress to, @Nullable EmailAddress replyTo, String subject, String body) {}
