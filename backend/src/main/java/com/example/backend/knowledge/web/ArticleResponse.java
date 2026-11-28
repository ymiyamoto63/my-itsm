package com.example.backend.knowledge.web;

import com.example.backend.knowledge.domain.Article;
import java.time.Instant;
import java.util.UUID;

record ArticleResponse(UUID id, String title, String body, boolean published, Instant updatedAt) {

    static ArticleResponse of(Article article) {
        return new ArticleResponse(
                article.id().value(), article.title(), article.body(), article.published(), article.updatedAt());
    }
}
