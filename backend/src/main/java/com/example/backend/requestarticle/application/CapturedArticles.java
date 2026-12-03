package com.example.backend.requestarticle.application;

import com.example.backend.knowledge.domain.ArticleId;
import com.example.backend.request.domain.RequestId;
import com.example.backend.requestarticle.domain.CapturedArticle;
import java.util.List;

public interface CapturedArticles {

    void link(ArticleId article, RequestId request);

    List<CapturedArticle> findFor(RequestId request);
}
