package com.example.backend.selfservice.helpcenter.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults.FoundArticle;
import com.example.backend.selfservice.helpcenter.domain.HelpCenterResults.FoundRequestType;
import com.example.backend.selfservice.knowledge.application.KnowledgeBase;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.SearchTerms;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class HelpCenter {

    private final ItServiceAdministration itServices;
    private final KnowledgeBase knowledge;
    private final ItServices catalog;

    public HelpCenter(ItServiceAdministration itServices, KnowledgeBase knowledge, ItServices catalog) {
        this.itServices = itServices;
        this.knowledge = knowledge;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public HelpCenterResults search(User viewer, SearchTerms search) {
        if (search.terms().isEmpty()) {
            return new HelpCenterResults(List.of(), List.of());
        }
        List<ItService> all = itServices.listItServicesFor(viewer);
        List<FoundRequestType> types = all.stream()
                .flatMap(itService -> itServices.listRequestTypesFor(viewer, itService.key()).stream()
                        .filter(type -> type.acceptsReporter(viewer)
                                && search.matches(type.name(), type.description(), type.group()))
                        .map(type -> new FoundRequestType(itService, type)))
                .toList();
        List<FoundArticle> articles = new ArrayList<>();
        all.forEach(itService -> knowledge.search(viewer, itService.key(), search).stream()
                .filter(Article::published)
                .map(article -> new FoundArticle(itService, article))
                .forEach(articles::add));
        Set<ItServiceId> usable = all.stream().map(ItService::id).collect(Collectors.toSet());
        catalog.findAll().stream()
                .filter(itService -> !usable.contains(itService.id()))
                .forEach(itService -> knowledge.searchPublic(itService.key(), search).stream()
                        .map(article -> new FoundArticle(itService, article))
                        .forEach(articles::add));
        return new HelpCenterResults(types, articles);
    }
}
