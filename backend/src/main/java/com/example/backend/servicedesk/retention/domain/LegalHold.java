package com.example.backend.servicedesk.retention.domain;

import java.time.Instant;

public record LegalHold(LegalHoldId id, HeldTarget target, String placedBy, Instant placedAt) {}
