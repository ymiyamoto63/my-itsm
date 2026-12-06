package com.example.backend.selfservice.announcement.domain;

import com.example.backend.platform.identity.domain.UserId;
import java.util.Set;

public record AnnouncementMailed(AnnouncementDraft announcement, String itServiceName, Set<UserId> recipients) {

    public AnnouncementMailed {
        recipients = Set.copyOf(recipients);
    }
}
