package com.example.backend.selfservice.knowledge.web;

import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import jakarta.validation.constraints.NotNull;

record ArticleRequest(
        @NotNull String title,
        @NotNull String body,
        @NotNull Boolean published) {

    ArticleDraft toDraft() {
        return new ArticleDraft(title, body, published);
    }
}
