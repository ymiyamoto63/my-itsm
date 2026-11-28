package com.example.backend.identity.application;

import com.example.backend.identity.domain.User;

public record UserAccount(User user, String passwordHash) {}
