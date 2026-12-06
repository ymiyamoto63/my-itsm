package com.example.backend.selfservice.announcement.domain;

import java.util.Collection;

public enum ServiceCondition {
    OPERATIONAL,
    MAINTENANCE,
    OUTAGE;

    public static ServiceCondition of(Collection<Announcement> shown) {
        if (shown.stream().anyMatch(announcement -> announcement.draft().tone() == Tone.OUTAGE)) {
            return OUTAGE;
        }
        if (shown.stream().anyMatch(announcement -> announcement.draft().tone() == Tone.MAINTENANCE)) {
            return MAINTENANCE;
        }
        return OPERATIONAL;
    }
}
