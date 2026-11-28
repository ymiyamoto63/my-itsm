package com.example.backend.notification.domain;

import com.example.backend.identity.domain.UserId;

public record Notice(UserId recipient, String subject, String body) {}
