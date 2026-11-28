package com.example.backend.knowledge.web;

import com.example.backend.knowledge.domain.ArticleDraft;
import jakarta.validation.constraints.NotNull;

record ArticleRequest(
        @NotNull String title,
        @NotNull String body,
        @NotNull Boolean published) {

    ArticleDraft toDraft() {
        return new ArticleDraft(title, body, published);
    }
}
