package com.example.backend.requestarticle.domain;

import com.example.backend.knowledge.domain.ArticleId;

public record CapturedArticle(ArticleId id, String title, boolean published) {}
