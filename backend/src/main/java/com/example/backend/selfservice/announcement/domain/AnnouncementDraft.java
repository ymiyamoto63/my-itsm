package com.example.backend.selfservice.announcement.domain;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record AnnouncementDraft(
        @Nullable ItServiceKey itService,
        List<CustomerScopeId> customers,
        String title,
        String body,
        Tone tone,
        Instant startsAt,
        @Nullable Instant endsAt) {

    public static final int TITLE_LIMIT = 100;
    public static final int BODY_LIMIT = 2_000;
    public static final int MAX_CUSTOMERS = 50;

    public AnnouncementDraft {
        title = Text.required(title, "title", TITLE_LIMIT);
        body = Text.optional(body, "body", BODY_LIMIT);
        customers = customers.stream().distinct().toList();
        if (customers.size() > MAX_CUSTOMERS) {
            throw new InvalidInputException("an announcement names at most " + MAX_CUSTOMERS + " customers");
        }
        if (itService == null && !customers.isEmpty()) {
            throw new InvalidInputException("only an announcement of a service names customers");
        }
        if (endsAt != null && !endsAt.isAfter(startsAt)) {
            throw new InvalidInputException("an announcement ends after it starts");
        }
    }
}
