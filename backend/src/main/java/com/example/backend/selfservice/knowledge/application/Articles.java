package com.example.backend.selfservice.knowledge.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.Thumbnail;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.Optional;

public interface Articles {

    List<Article> search(ItServiceId itService, SearchTerms search);

    Optional<Article> find(ItServiceId itService, ArticleId id);

    Article insert(ItServiceId itService, ArticleDraft draft);

    Optional<Article> update(ItServiceId itService, ArticleId id, ArticleDraft draft);

    boolean delete(ItServiceId itService, ArticleId id);

    Optional<Thumbnail> thumbnail(ArticleId id);

    void setThumbnail(ArticleId id, Thumbnail thumbnail);

    void removeThumbnail(ArticleId id);

    void rate(ArticleId id, UserId rater, boolean helpful);
}
