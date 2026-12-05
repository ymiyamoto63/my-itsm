package com.example.backend.selfservice.helpcenter.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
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

    private final SupportDeskAdministration supportDesks;
    private final KnowledgeBase knowledge;

    public HelpCenter(SupportDeskAdministration supportDesks, KnowledgeBase knowledge) {
        this.supportDesks = supportDesks;
        this.knowledge = knowledge;
    }

    @Transactional(readOnly = true)
    public HelpCenterResults search(User viewer, SearchTerms search) {
        if (search.terms().isEmpty()) {
            return new HelpCenterResults(List.of(), List.of());
        }
        List<SupportDesk> all = supportDesks.listSupportDesksFor(viewer);
        List<FoundRequestType> types = all.stream()
                .flatMap(supportDesk -> supportDesks.listRequestTypesFor(viewer, supportDesk.key()).stream()
                        .filter(type -> search.matches(type.name(), type.description(), type.group()))
                        .map(type -> new FoundRequestType(supportDesk, type)))
                .toList();
        List<FoundArticle> articles = all.stream()
                .flatMap(supportDesk -> knowledge.search(viewer, supportDesk.key(), search).stream()
                        .filter(Article::published)
                        .map(article -> new FoundArticle(supportDesk, article)))
                .toList();
        return new HelpCenterResults(types, articles);
    }
}
