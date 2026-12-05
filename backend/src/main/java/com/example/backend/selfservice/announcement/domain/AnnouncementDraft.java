package com.example.backend.selfservice.announcement.domain;

import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record AnnouncementDraft(
        @Nullable SupportDeskKey supportDesk,
        String title,
        String body,
        Tone tone,
        Instant startsAt,
        @Nullable Instant endsAt) {

    public static final int TITLE_LIMIT = 100;
    public static final int BODY_LIMIT = 2_000;

    public AnnouncementDraft {
        title = Text.required(title, "title", TITLE_LIMIT);
        body = Text.optional(body, "body", BODY_LIMIT);
        if (endsAt != null && !endsAt.isAfter(startsAt)) {
            throw new InvalidInputException("an announcement ends after it starts");
        }
    }
}
