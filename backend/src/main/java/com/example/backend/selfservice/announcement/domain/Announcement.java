package com.example.backend.selfservice.announcement.domain;

import java.time.Instant;

public record Announcement(AnnouncementId id, AnnouncementDraft draft) {

    public boolean isShownAt(Instant now) {
        Instant endsAt = draft.endsAt();
        return !draft.startsAt().isAfter(now) && (endsAt == null || endsAt.isAfter(now));
    }
}
