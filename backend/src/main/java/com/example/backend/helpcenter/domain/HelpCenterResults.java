package com.example.backend.helpcenter.domain;

import com.example.backend.knowledge.domain.Article;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.ServiceProject;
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
