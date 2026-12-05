package com.example.backend.selfservice.knowledge.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.Thumbnail;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.Optional;

public interface Articles {

    List<Article> search(SupportDeskId supportDesk, SearchTerms search);

    Optional<Article> find(SupportDeskId supportDesk, ArticleId id);

    Article insert(SupportDeskId supportDesk, ArticleDraft draft);

    Optional<Article> update(SupportDeskId supportDesk, ArticleId id, ArticleDraft draft);

    boolean delete(SupportDeskId supportDesk, ArticleId id);

    Optional<Thumbnail> thumbnail(ArticleId id);

    void setThumbnail(ArticleId id, Thumbnail thumbnail);

    void removeThumbnail(ArticleId id);

    void rate(ArticleId id, UserId rater, boolean helpful);
}
