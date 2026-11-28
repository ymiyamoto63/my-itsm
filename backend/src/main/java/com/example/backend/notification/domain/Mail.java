package com.example.backend.notification.domain;

import com.example.backend.identity.domain.EmailAddress;

public record Mail(EmailAddress to, String subject, String body) {}
