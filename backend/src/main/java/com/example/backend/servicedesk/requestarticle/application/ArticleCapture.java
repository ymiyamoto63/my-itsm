package com.example.backend.servicedesk.requestarticle.application;

import com.example.backend.selfservice.knowledge.application.KnowledgeBase;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.requestarticle.domain.ArticleOutline;
import com.example.backend.servicedesk.requestarticle.domain.CapturedArticle;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ArticleCapture {

    public static final int MAX_PER_REQUEST = 10;

    private final RequestChanges requests;
    private final RequestActivities activities;
    private final KnowledgeBase knowledge;
    private final CapturedArticles captured;

    public ArticleCapture(
            RequestChanges requests, RequestActivities activities, KnowledgeBase knowledge, CapturedArticles captured) {
        this.requests = requests;
        this.activities = activities;
        this.knowledge = knowledge;
        this.captured = captured;
    }

    @Transactional(readOnly = true)
    public List<CapturedArticle> madeFrom(RequestKey key) {
        return captured.findFor(requests.get(key).id());
    }

    @Transactional
    public CapturedArticle capture(RequestKey key) {
        ServiceRequest request = requests.get(key);
        if (request.status().category().isOpen()) {
            throw new InvalidInputException("an article is made from a resolved request");
        }
        if (captured.findFor(request.id()).size() >= MAX_PER_REQUEST) {
            throw new InvalidInputException("a request makes at most " + MAX_PER_REQUEST + " articles");
        }
        Article article =
                knowledge.write(key.supportDesk(), ArticleOutline.of(request, activities.findByRequest(request.id())));
        captured.link(article.id(), request.id());
        return new CapturedArticle(article.id(), article.title(), article.published());
    }
}
