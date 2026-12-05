package com.example.backend.selfservice.helpcenter.domain;

import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.selfservice.knowledge.domain.Article;
import java.util.List;

public record HelpCenterResults(List<FoundRequestType> requestTypes, List<FoundArticle> articles) {

    public static final int LIMIT = 10;

    public record FoundRequestType(ItService itService, RequestType type) {}

    public record FoundArticle(ItService itService, Article article) {}

    public HelpCenterResults {
        requestTypes = requestTypes.stream().limit(LIMIT).toList();
        articles = articles.stream().limit(LIMIT).toList();
    }
}
