package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleAudience;
import java.util.List;

public record NamedAudience(ItServiceId itService, CustomerScopeId customer) {

    public static List<NamedAudience> of(ItServiceId itService, Article article) {
        if (article.audience() != ArticleAudience.CUSTOMERS) {
            return List.of();
        }
        return article.customers().stream()
                .map(customer -> new NamedAudience(itService, customer))
                .toList();
    }

    public AudienceKey key() {
        return AudienceKey.customer(itService, customer);
    }
}
