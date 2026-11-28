package com.example.backend.request.domain;

import com.example.backend.identity.domain.UserId;

public record Participant(UserId id, String displayName) {}
