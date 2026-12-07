package com.example.backend.selfservice.knowledge.domain;

import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.List;

public record ArticleDraft(
        String title, String body, boolean published, ArticleAudience audience, List<CustomerScopeId> customers) {

    public static final int MAX_CUSTOMERS = 50;

    public ArticleDraft {
        title = Text.required(title, "title", 120);
        body = Text.required(body, "body", 20_000);
        customers = customers.stream().distinct().toList();
        if (customers.size() > MAX_CUSTOMERS) {
            throw new InvalidInputException("an article names at most " + MAX_CUSTOMERS + " customers");
        }
        if ((audience == ArticleAudience.CUSTOMERS) == customers.isEmpty()) {
            throw new InvalidInputException("an article names customers exactly when it is shown to them only");
        }
    }
}
