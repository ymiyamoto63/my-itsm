package com.example.backend.identity.domain;

import java.net.URI;

public record PasswordResetRequested(User user, URI link) {}
