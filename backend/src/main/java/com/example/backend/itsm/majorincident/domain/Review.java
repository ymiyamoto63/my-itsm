package com.example.backend.itsm.majorincident.domain;

import com.example.backend.platform.identity.domain.Participant;
import java.time.Instant;

public record Review(ReviewDraft draft, Participant reviewedBy, Instant reviewedAt) {}
