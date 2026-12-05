package com.example.backend.selfservice.knowledge.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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

    private final SupportDeskAdministration supportDesks;
    private final Articles articles;

    public KnowledgeBase(SupportDeskAdministration supportDesks, Articles articles) {
        this.supportDesks = supportDesks;
        this.articles = articles;
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> search(User viewer, SupportDeskKey key, SearchTerms search) {
        return articles.search(supportDeskIdFor(viewer, key), search).stream()
                .filter(article -> article.isVisibleTo(viewer))
                .toList();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Article read(User viewer, SupportDeskKey key, ArticleId id) {
        return articles.find(supportDeskIdFor(viewer, key), id)
                .filter(article -> article.isVisibleTo(viewer))
                .orElseThrow(() -> notFound(id));
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Article> suggest(User viewer, SupportDeskKey key, String text) {
        return ArticleSuggestions.forText(text, articles.search(supportDeskIdFor(viewer, key), SearchTerms.none()));
    }

    @SignedIn
    @Transactional
    public void rate(User rater, SupportDeskKey key, ArticleId id, boolean helpful) {
        articles.rate(read(rater, key, id).id(), rater.id(), helpful);
    }

    @SignedIn
    @Transactional(readOnly = true)
    public Thumbnail thumbnail(User viewer, SupportDeskKey key, ArticleId id) {
        return articles.thumbnail(read(viewer, key, id).id()).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Article setThumbnail(SupportDeskKey key, ArticleId id, Thumbnail thumbnail) {
        articles.setThumbnail(found(key, id).id(), thumbnail);
        return found(key, id);
    }

    @Transactional
    public Article removeThumbnail(SupportDeskKey key, ArticleId id) {
        articles.removeThumbnail(found(key, id).id());
        return found(key, id);
    }

    @Transactional
    public Article write(SupportDeskKey key, ArticleDraft draft) {
        return articles.insert(supportDeskId(key), draft);
    }

    @Transactional
    public Article rewrite(SupportDeskKey key, ArticleId id, ArticleDraft draft) {
        return articles.update(supportDeskId(key), id, draft).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public void delete(SupportDeskKey key, ArticleId id) {
        if (!articles.delete(supportDeskId(key), id)) {
            throw notFound(id);
        }
    }

    private Article found(SupportDeskKey key, ArticleId id) {
        return articles.find(supportDeskId(key), id).orElseThrow(() -> notFound(id));
    }

    private SupportDeskId supportDeskIdFor(User viewer, SupportDeskKey key) {
        return supportDesks.getSupportDeskFor(viewer, key).id();
    }

    private SupportDeskId supportDeskId(SupportDeskKey key) {
        return supportDesks.getSupportDesk(key).id();
    }

    private static NotFoundException notFound(ArticleId id) {
        return new NotFoundException("no article " + id.value());
    }
}
