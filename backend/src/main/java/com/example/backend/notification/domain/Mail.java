package com.example.backend.notification.domain;

import com.example.backend.identity.domain.EmailAddress;
import org.jspecify.annotations.Nullable;

public record Mail(EmailAddress to, @Nullable EmailAddress replyTo, String subject, String body) {}
