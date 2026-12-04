package com.example.backend.selfservice.knowledge.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.ArticleSuggestions;
import com.example.backend.selfservice.knowledge.domain.Thumbnail;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class KnowledgeBase {

    private final ProjectAdministration projects;
    private final Articles articles;

    public KnowledgeBase(ProjectAdministration projects, Articles articles) {
        this.projects = projects;
        this.articles = articles;
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> search(User viewer, ProjectKey key, SearchTerms search) {
        return articles.search(projectIdFor(viewer, key), search).stream()
                .filter(article -> article.isVisibleTo(viewer))
                .toList();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Article read(User viewer, ProjectKey key, ArticleId id) {
        return articles.find(projectIdFor(viewer, key), id)
                .filter(article -> article.isVisibleTo(viewer))
                .orElseThrow(() -> notFound(id));
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> suggest(User viewer, ProjectKey key, String text) {
        return ArticleSuggestions.forText(text, articles.search(projectIdFor(viewer, key), SearchTerms.none()));
    }

    @SignedIn
    @Transactional
    public void rate(User rater, ProjectKey key, ArticleId id, boolean helpful) {
        articles.rate(read(rater, key, id).id(), rater.id(), helpful);
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Thumbnail thumbnail(User viewer, ProjectKey key, ArticleId id) {
        return articles.thumbnail(read(viewer, key, id).id()).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Article setThumbnail(ProjectKey key, ArticleId id, Thumbnail thumbnail) {
        articles.setThumbnail(found(key, id).id(), thumbnail);
        return found(key, id);
    }

    @Transactional
    public Article removeThumbnail(ProjectKey key, ArticleId id) {
        articles.removeThumbnail(found(key, id).id());
        return found(key, id);
    }

    @Transactional
    public Article write(ProjectKey key, ArticleDraft draft) {
        return articles.insert(projectId(key), draft);
    }

    @Transactional
    public Article rewrite(ProjectKey key, ArticleId id, ArticleDraft draft) {
        return articles.update(projectId(key), id, draft).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public void delete(ProjectKey key, ArticleId id) {
        if (!articles.delete(projectId(key), id)) {
            throw notFound(id);
        }
    }

    private Article found(ProjectKey key, ArticleId id) {
        return articles.find(projectId(key), id).orElseThrow(() -> notFound(id));
    }

    private ProjectId projectIdFor(User viewer, ProjectKey key) {
        return projects.getProjectFor(viewer, key).id();
    }

    private ProjectId projectId(ProjectKey key) {
        return projects.getProject(key).id();
    }

    private static NotFoundException notFound(ArticleId id) {
        return new NotFoundException("no article " + id.value());
    }
}
