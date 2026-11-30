package com.example.backend.majorincident.domain;

import com.example.backend.identity.domain.Participant;
import java.time.Instant;

public record Review(ReviewDraft draft, Participant reviewedBy, Instant reviewedAt) {}
