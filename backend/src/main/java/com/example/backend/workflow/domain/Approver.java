package com.example.backend.workflow.domain;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Participant;

public record Approver(Participant participant, EmailAddress email) {}
