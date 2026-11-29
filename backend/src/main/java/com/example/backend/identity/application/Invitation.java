package com.example.backend.identity.application;

import java.net.URI;

public record Invitation(UserAccount account, URI link) {}
