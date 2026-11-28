package com.example.backend.knowledge.domain;

import com.example.backend.identity.domain.User;
import java.time.Instant;

public record Article(
        ArticleId id, String title, String body, boolean published, Instant updatedAt, Feedback feedback) {

    public boolean isVisibleTo(User viewer) {
        return published || viewer.role().isStaff();
    }
}
