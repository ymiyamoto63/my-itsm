package com.example.backend.knowledge.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.knowledge.domain.Article;
import com.example.backend.knowledge.domain.ArticleDraft;
import com.example.backend.knowledge.domain.ArticleId;
import com.example.backend.knowledge.domain.ArticleSearch;
import com.example.backend.knowledge.domain.Thumbnail;
import com.example.backend.project.domain.ProjectId;
import java.util.List;
import java.util.Optional;

public interface Articles {

    List<Article> search(ProjectId project, ArticleSearch search);

    Optional<Article> find(ProjectId project, ArticleId id);

    Article insert(ProjectId project, ArticleDraft draft);

    Optional<Article> update(ProjectId project, ArticleId id, ArticleDraft draft);

    boolean delete(ProjectId project, ArticleId id);

    Optional<Thumbnail> thumbnail(ArticleId id);

    void setThumbnail(ArticleId id, Thumbnail thumbnail);

    void removeThumbnail(ArticleId id);

    void rate(ArticleId id, UserId rater, boolean helpful);
}
