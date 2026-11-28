package com.example.backend.identity.domain;

public record User(UserId id, EmailAddress email, String displayName, Role role) {}
