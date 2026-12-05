package com.example.backend.selfservice.helpcenter.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults.FoundArticle;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults.FoundRequestType;
import com.example.backend.selfservice.knowledge.application.KnowledgeBase;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class HelpCenter {

    private final ItServiceAdministration itServices;
    private final KnowledgeBase knowledge;

    public HelpCenter(ItServiceAdministration itServices, KnowledgeBase knowledge) {
        this.itServices = itServices;
        this.knowledge = knowledge;
    }

    @Transactional(readOnly = true)
    public HelpCenterResults search(User viewer, SearchTerms search) {
        if (search.terms().isEmpty()) {
            return new HelpCenterResults(List.of(), List.of());
        }
        List<ItService> all = itServices.listItServicesFor(viewer);
        List<FoundRequestType> types = all.stream()
                .flatMap(itService -> itServices.listRequestTypesFor(viewer, itService.key()).stream()
                        .filter(type -> search.matches(type.name(), type.description(), type.group()))
                        .map(type -> new FoundRequestType(itService, type)))
                .toList();
        List<FoundArticle> articles = all.stream()
                .flatMap(itService -> knowledge.search(viewer, itService.key(), search).stream()
                        .filter(Article::published)
                        .map(article -> new FoundArticle(itService, article)))
                .toList();
        return new HelpCenterResults(types, articles);
    }
}
