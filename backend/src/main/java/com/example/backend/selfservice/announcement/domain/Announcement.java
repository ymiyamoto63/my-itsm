package com.example.backend.selfservice.announcement.domain;

import com.example.backend.platform.organization.domain.Memberships;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Announcement(
        AnnouncementId id,
        AnnouncementDraft draft,
        @Nullable Instant notifiedAt) {

    public static final Duration UPCOMING = Duration.ofDays(30);

    public boolean isShownAt(Instant now) {
        Instant endsAt = draft.endsAt();
        return !draft.startsAt().isAfter(now) && (endsAt == null || endsAt.isAfter(now));
    }

    public boolean isFor(Memberships memberships) {
        return draft.customers().isEmpty() || draft.customers().stream().anyMatch(memberships::include);
    }

    public boolean isUpcomingAt(Instant now) {
        return draft.tone() != Tone.INFO
                && draft.startsAt().isAfter(now)
                && !draft.startsAt().isAfter(now.plus(UPCOMING));
    }
}
