package com.example.backend.request.domain;

import com.example.backend.identity.domain.EmailAddress;

public record Approver(Participant participant, EmailAddress email) {}
