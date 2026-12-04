package com.example.backend.selfservice.knowledge.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.Thumbnail;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.Optional;

public interface Articles {

    List<Article> search(ProjectId project, SearchTerms search);

    Optional<Article> find(ProjectId project, ArticleId id);

    Article insert(ProjectId project, ArticleDraft draft);

    Optional<Article> update(ProjectId project, ArticleId id, ArticleDraft draft);

    boolean delete(ProjectId project, ArticleId id);

    Optional<Thumbnail> thumbnail(ArticleId id);

    void setThumbnail(ArticleId id, Thumbnail thumbnail);

    void removeThumbnail(ArticleId id);

    void rate(ArticleId id, UserId rater, boolean helpful);
}
