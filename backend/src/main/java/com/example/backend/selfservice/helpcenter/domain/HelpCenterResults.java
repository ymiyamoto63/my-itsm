package com.example.backend.selfservice.helpcenter.domain;

import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.selfservice.knowledge.domain.Article;
import java.util.List;

public record HelpCenterResults(List<FoundRequestType> requestTypes, List<FoundArticle> articles) {

    public static final int LIMIT = 10;

    public record FoundRequestType(ServiceProject project, RequestType type) {}

    public record FoundArticle(ServiceProject project, Article article) {}

    public HelpCenterResults {
        requestTypes = requestTypes.stream().limit(LIMIT).toList();
        articles = articles.stream().limit(LIMIT).toList();
    }
}
