package com.example.backend.selfservice.knowledge.web;

import com.example.backend.selfservice.knowledge.domain.ArticleAudience;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

record ArticleRequest(
        @NotNull String title,
        @NotNull String body,
        @NotNull Boolean published,
        @NotNull ArticleAudience audience,
        @NotNull List<@NotNull @Valid ArticleCustomer> customers) {

    ArticleDraft toDraft() {
        return new ArticleDraft(
                title,
                body,
                published,
                audience,
                customers.stream().map(ArticleCustomer::ref).toList());
    }
}
