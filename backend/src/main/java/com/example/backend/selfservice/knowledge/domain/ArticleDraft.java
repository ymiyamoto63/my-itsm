package com.example.backend.selfservice.knowledge.domain;

import com.example.backend.shared.domain.Text;

public record ArticleDraft(String title, String body, boolean published) {

    public ArticleDraft {
        title = Text.required(title, "title", 120);
        body = Text.required(body, "body", 20_000);
    }
}
