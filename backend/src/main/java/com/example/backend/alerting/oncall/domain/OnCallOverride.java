package com.example.backend.alerting.oncall.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;

public record OnCallOverride(UserId user, Instant startsAt, Instant endsAt) {

    public OnCallOverride {
        if (!endsAt.isAfter(startsAt)) {
            throw new InvalidInputException("an override must end after it starts");
        }
    }

    boolean covers(Instant at) {
        return !at.isBefore(startsAt) && at.isBefore(endsAt);
    }
}
