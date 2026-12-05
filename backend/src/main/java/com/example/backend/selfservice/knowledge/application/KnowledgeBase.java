package com.example.backend.selfservice.knowledge.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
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

    private final ItServiceAdministration itServices;
    private final Articles articles;

    public KnowledgeBase(ItServiceAdministration itServices, Articles articles) {
        this.itServices = itServices;
        this.articles = articles;
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> search(User viewer, ItServiceKey key, SearchTerms search) {
        return articles.search(itServiceIdFor(viewer, key), search).stream()
                .filter(article -> article.isVisibleTo(viewer))
                .toList();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Article read(User viewer, ItServiceKey key, ArticleId id) {
        return articles.find(itServiceIdFor(viewer, key), id)
                .filter(article -> article.isVisibleTo(viewer))
                .orElseThrow(() -> notFound(id));
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> suggest(User viewer, ItServiceKey key, String text) {
        return ArticleSuggestions.forText(text, articles.search(itServiceIdFor(viewer, key), SearchTerms.none()));
    }

    @SignedIn
    @Transactional
    public void rate(User rater, ItServiceKey key, ArticleId id, boolean helpful) {
        articles.rate(read(rater, key, id).id(), rater.id(), helpful);
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Thumbnail thumbnail(User viewer, ItServiceKey key, ArticleId id) {
        return articles.thumbnail(read(viewer, key, id).id()).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Article setThumbnail(ItServiceKey key, ArticleId id, Thumbnail thumbnail) {
        articles.setThumbnail(found(key, id).id(), thumbnail);
        return found(key, id);
    }

    @Transactional
    public Article removeThumbnail(ItServiceKey key, ArticleId id) {
        articles.removeThumbnail(found(key, id).id());
        return found(key, id);
    }

    @Transactional
    public Article write(ItServiceKey key, ArticleDraft draft) {
        return articles.insert(itServiceId(key), draft);
    }

    @Transactional
    public Article rewrite(ItServiceKey key, ArticleId id, ArticleDraft draft) {
        return articles.update(itServiceId(key), id, draft).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public void delete(ItServiceKey key, ArticleId id) {
        if (!articles.delete(itServiceId(key), id)) {
            throw notFound(id);
        }
    }

    private Article found(ItServiceKey key, ArticleId id) {
        return articles.find(itServiceId(key), id).orElseThrow(() -> notFound(id));
    }

    private ItServiceId itServiceIdFor(User viewer, ItServiceKey key) {
        return itServices.getItServiceFor(viewer, key).id();
    }

    private ItServiceId itServiceId(ItServiceKey key) {
        return itServices.getItService(key).id();
    }

    private static NotFoundException notFound(ArticleId id) {
        return new NotFoundException("no article " + id.value());
    }
}
