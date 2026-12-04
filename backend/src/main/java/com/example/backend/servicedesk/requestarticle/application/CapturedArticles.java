package com.example.backend.servicedesk.requestarticle.application;

import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.requestarticle.domain.CapturedArticle;
import java.util.List;

public interface CapturedArticles {

    void link(ArticleId article, RequestId request);

    List<CapturedArticle> findFor(RequestId request);
}
