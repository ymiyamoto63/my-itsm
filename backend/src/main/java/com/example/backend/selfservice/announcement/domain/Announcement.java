package com.example.backend.selfservice.announcement.domain;

import java.time.Duration;
import java.time.Instant;

public record Announcement(AnnouncementId id, AnnouncementDraft draft) {

    public static final Duration UPCOMING = Duration.ofDays(30);

    public boolean isShownAt(Instant now) {
        Instant endsAt = draft.endsAt();
        return !draft.startsAt().isAfter(now) && (endsAt == null || endsAt.isAfter(now));
    }

    public boolean isUpcomingAt(Instant now) {
        return draft.tone() != Tone.INFO
                && draft.startsAt().isAfter(now)
                && !draft.startsAt().isAfter(now.plus(UPCOMING));
    }
}
