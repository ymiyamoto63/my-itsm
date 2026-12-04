package com.example.backend.alerting.oncall.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

public record OnCallPlan(LocalDateTime firstHandoff, int shiftDays, List<UserId> members, List<Cover> overrides) {

    public record Cover(UserId user, LocalDateTime startsAt, LocalDateTime endsAt) {}

    public OnCallRotation in(ZoneId zone) {
        return new OnCallRotation(
                firstHandoff,
                shiftDays,
                members,
                overrides.stream()
                        .map(cover -> new OnCallOverride(
                                cover.user(),
                                cover.startsAt().atZone(zone).toInstant(),
                                cover.endsAt().atZone(zone).toInstant()))
                        .toList());
    }
}
