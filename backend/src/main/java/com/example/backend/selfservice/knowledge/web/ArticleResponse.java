package com.example.backend.selfservice.knowledge.web;

import com.example.backend.selfservice.knowledge.domain.Article;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ArticleResponse(
        UUID id,
        String title,
        String body,
        boolean published,
        Instant updatedAt,
        int helpful,
        int unhelpful,
        @Nullable Instant thumbnailUpdatedAt) {

    static ArticleResponse of(Article article) {
        return new ArticleResponse(
                article.id().value(),
                article.title(),
                article.body(),
                article.published(),
                article.updatedAt(),
                article.feedback().helpful(),
                article.feedback().unhelpful(),
                article.thumbnailUpdatedAt());
    }
}
