package com.example.backend.servicedesk.delegation.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;

public record ApprovalDelegation(UserId delegator, Participant delegate) {}
