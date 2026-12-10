package com.example.backend.selfservice.knowledge.domain;

import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.Readership;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.Text;
import java.util.List;

public record ArticleDraft(
        String title, String body, boolean published, Audience audience, List<CustomerScopeId> customers) {

    public ArticleDraft {
        title = Text.required(title, "title", 120);
        body = Text.required(body, "body", 20_000);
        customers = new Readership(audience, customers).customers();
    }
}
