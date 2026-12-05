package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.identity.domain.User;

public record ItServiceCreated(ItService itService, User creator) {}
