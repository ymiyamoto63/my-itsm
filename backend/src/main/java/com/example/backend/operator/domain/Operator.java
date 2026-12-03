package com.example.backend.operator.domain;

import com.example.backend.identity.domain.EmailAddress;

public record Operator(OperatorId id, EmailAddress email, String displayName) {}
