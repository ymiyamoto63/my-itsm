package com.example.backend.servicedesk.requestarticle.domain;

import com.example.backend.selfservice.knowledge.domain.ArticleId;

public record CapturedArticle(ArticleId id, String title, boolean published) {}
