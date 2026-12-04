package com.example.backend.alerting.oncall.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record OnCallShift(@Nullable UserId user, Instant startsAt, Instant endsAt, boolean override) {}
