package com.example.backend.platform.workflow.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;

public record Approver(Participant participant, EmailAddress email) {}
