package com.example.backend.selfservice.knowledge.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import java.time.Instant;
import java.util.List;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

public record Article(
        ArticleId id,
        String title,
        String body,
        boolean published,
        Audience audience,
        List<CustomerScopeId> customers,
        Instant updatedAt,
        Feedback feedback,
        @Nullable Instant thumbnailUpdatedAt) {

    public Article {
        customers = List.copyOf(customers);
    }

    public boolean isVisibleTo(User viewer, boolean usesService, Predicate<CustomerScopeId> reaches) {
        return viewer.role().isStaff() || isShownToCustomer(usesService, reaches);
    }

    private boolean isShownToCustomer(boolean usesService, Predicate<CustomerScopeId> reaches) {
        return published
                && audience.showsToCustomer(
                        usesService, () -> customers.stream().anyMatch(reaches));
    }
}
