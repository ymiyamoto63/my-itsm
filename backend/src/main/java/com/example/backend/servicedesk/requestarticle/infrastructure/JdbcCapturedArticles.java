package com.example.backend.servicedesk.requestarticle.infrastructure;

import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.requestarticle.application.CapturedArticles;
import com.example.backend.servicedesk.requestarticle.domain.CapturedArticle;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCapturedArticles implements CapturedArticles {

    private final JdbcClient jdbc;

    JdbcCapturedArticles(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void link(ArticleId article, RequestId request) {
        var _ = jdbc.sql("INSERT INTO request_articles (article_id, request_id) VALUES (:article, :request)")
                .param("article", article.value())
                .param("request", request.value())
                .update();
    }

    @Override
    public List<CapturedArticle> findFor(RequestId request) {
        return jdbc.sql("""
                        SELECT a.id, a.title, a.published
                        FROM request_articles ra JOIN articles a ON a.id = ra.article_id
                        WHERE ra.request_id = :request
                        ORDER BY a.id
                        """)
                .param("request", request.value())
                .query((rs, row) -> new CapturedArticle(
                        new ArticleId(rs.getObject("id", UUID.class)),
                        rs.getString("title"),
                        rs.getBoolean("published")))
                .list();
    }
}
