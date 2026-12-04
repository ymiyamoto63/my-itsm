package com.example.backend.platform.identity.application;

import java.net.URI;

public record Invitation(UserAccount account, URI link) {}
