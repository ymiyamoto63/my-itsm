package com.example.backend.selfservice.knowledge.web;

import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleAudience;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ArticleResponse(
        UUID id,
        String title,
        String body,
        boolean published,
        ArticleAudience audience,
        List<ArticleCustomer> customers,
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
                article.audience(),
                article.customers().stream().map(ArticleCustomer::of).toList(),
                article.updatedAt(),
                article.feedback().helpful(),
                article.feedback().unhelpful(),
                article.thumbnailUpdatedAt());
    }
}
