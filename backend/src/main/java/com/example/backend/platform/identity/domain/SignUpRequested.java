package com.example.backend.platform.identity.domain;

import java.net.URI;

public record SignUpRequested(User user, URI link) {}
