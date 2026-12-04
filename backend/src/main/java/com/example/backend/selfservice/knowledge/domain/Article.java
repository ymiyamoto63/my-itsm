package com.example.backend.selfservice.knowledge.domain;

import com.example.backend.platform.identity.domain.User;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Article(
        ArticleId id,
        String title,
        String body,
        boolean published,
        Instant updatedAt,
        Feedback feedback,
        @Nullable Instant thumbnailUpdatedAt) {

    public boolean isVisibleTo(User viewer) {
        return published || viewer.role().isStaff();
    }
}
