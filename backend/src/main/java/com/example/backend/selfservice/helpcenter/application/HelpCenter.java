package com.example.backend.selfservice.helpcenter.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ServiceProject;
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

    private final ProjectAdministration projects;
    private final KnowledgeBase knowledge;

    public HelpCenter(ProjectAdministration projects, KnowledgeBase knowledge) {
        this.projects = projects;
        this.knowledge = knowledge;
    }

    @Transactional(readOnly = true)
    public HelpCenterResults search(User viewer, SearchTerms search) {
        if (search.terms().isEmpty()) {
            return new HelpCenterResults(List.of(), List.of());
        }
        List<ServiceProject> all = projects.listProjectsFor(viewer);
        List<FoundRequestType> types = all.stream()
                .flatMap(project -> projects.listRequestTypesFor(viewer, project.key()).stream()
                        .filter(type -> search.matches(type.name(), type.description(), type.group()))
                        .map(type -> new FoundRequestType(project, type)))
                .toList();
        List<FoundArticle> articles = all.stream()
                .flatMap(project -> knowledge.search(viewer, project.key(), search).stream()
                        .filter(Article::published)
                        .map(article -> new FoundArticle(project, article)))
                .toList();
        return new HelpCenterResults(types, articles);
    }
}
