package com.example.backend.platform.identity.domain;

import java.net.URI;

public record PasswordResetRequested(User user, URI link) {}
