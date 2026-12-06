package com.example.backend.selfservice.knowledge.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.selfservice.knowledge.application.Articles;
import com.example.backend.selfservice.knowledge.domain.Article;
import com.example.backend.selfservice.knowledge.domain.ArticleDraft;
import com.example.backend.selfservice.knowledge.domain.ArticleId;
import com.example.backend.selfservice.knowledge.domain.Feedback;
import com.example.backend.selfservice.knowledge.domain.Thumbnail;
import com.example.backend.shared.domain.SearchTerms;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcArticles implements Articles {

    private static final String COLUMNS = """
            id, title, body, published, updated_at,
            (SELECT count(*) FROM article_feedback f WHERE f.article_id = articles.id AND f.helpful) AS helpful,
            (SELECT count(*) FROM article_feedback f WHERE f.article_id = articles.id AND NOT f.helpful) AS unhelpful,
            (SELECT t.updated_at FROM article_thumbnails t WHERE t.article_id = articles.id) AS thumbnail_updated_at
            """;

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcArticles(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public List<Article> search(ItServiceId itService, SearchTerms search) {
        List<String> terms = search.terms();
        String matchesEveryTerm = IntStream.range(0, terms.size())
                .mapToObj(i -> " AND (" + matches("title", i) + " OR " + matches("body", i) + ")")
                .collect(Collectors.joining());
        String termsInTitle = IntStream.range(0, terms.size())
                .mapToObj(i -> "(" + matches("title", i) + ")::int")
                .collect(Collectors.joining(" + ", "", " DESC, "));
        JdbcClient.StatementSpec statement = jdbc.sql(
                        "SELECT " + COLUMNS + " FROM articles WHERE service_id = :itService" + matchesEveryTerm
                                + " ORDER BY " + (terms.isEmpty() ? "" : termsInTitle) + "updated_at DESC")
                .param("itService", itService.value());
        for (int i = 0; i < terms.size(); i++) {
            statement = statement.param("term" + i, "%" + escapeLike(terms.get(i)) + "%");
        }
        return statement.query(JdbcArticles::article).list();
    }

    private static String matches(String column, int term) {
        return "lower(normalize(" + column + ", NFKC)) LIKE :term" + term + " ESCAPE '\\'";
    }

    private static String escapeLike(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    public Optional<Article> find(ItServiceId itService, ArticleId id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM articles WHERE service_id = :itService AND id = :id")
                .param("itService", itService.value())
                .param("id", id.value())
                .query(JdbcArticles::article)
                .optional();
    }

    @Override
    public Article insert(ItServiceId itService, ArticleDraft draft) {
        return jdbc.sql("INSERT INTO articles (service_id, title, body, published)"
                        + " VALUES (:itService, :title, :body, :published) RETURNING " + COLUMNS)
                .param("itService", itService.value())
                .param("title", draft.title())
                .param("body", draft.body())
                .param("published", draft.published())
                .query(JdbcArticles::article)
                .single();
    }

    @Override
    public Optional<Article> update(ItServiceId itService, ArticleId id, ArticleDraft draft) {
        return jdbc.sql("""
                        UPDATE articles
                        SET title = :title, body = :body, published = :published, updated_at = :now
                        WHERE service_id = :itService AND id = :id
                        RETURNING\s""" + COLUMNS)
                .param("now", OffsetDateTime.now(clock))
                .param("itService", itService.value())
                .param("id", id.value())
                .param("title", draft.title())
                .param("body", draft.body())
                .param("published", draft.published())
                .query(JdbcArticles::article)
                .optional();
    }

    @Override
    public boolean delete(ItServiceId itService, ArticleId id) {
        return jdbc.sql("DELETE FROM articles WHERE service_id = :itService AND id = :id")
                        .param("itService", itService.value())
                        .param("id", id.value())
                        .update()
                > 0;
    }

    @Override
    public Optional<Thumbnail> thumbnail(ArticleId id) {
        return jdbc.sql("SELECT image FROM article_thumbnails WHERE article_id = :id")
                .param("id", id.value())
                .query((rs, rowNum) -> Thumbnail.of(rs.getBytes("image")))
                .optional();
    }

    @Override
    public void setThumbnail(ArticleId id, Thumbnail thumbnail) {
        jdbc.sql("""
                        INSERT INTO article_thumbnails (article_id, image) VALUES (:id, :image)
                        ON CONFLICT (article_id) DO UPDATE SET image = :image, updated_at = :now
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .param("image", thumbnail.image())
                .update();
    }

    @Override
    public void removeThumbnail(ArticleId id) {
        jdbc.sql("DELETE FROM article_thumbnails WHERE article_id = :id")
                .param("id", id.value())
                .update();
    }

    @Override
    public void rate(ArticleId id, UserId rater, boolean helpful) {
        jdbc.sql("""
                        INSERT INTO article_feedback (article_id, user_id, helpful)
                        VALUES (:article, :rater, :helpful)
                        ON CONFLICT (article_id, user_id) DO UPDATE SET helpful = :helpful, updated_at = :now
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("article", id.value())
                .param("rater", rater.value())
                .param("helpful", helpful)
                .update();
    }

    private static Article article(ResultSet rs, int rowNum) throws SQLException {
        return new Article(
                new ArticleId(rs.getObject("id", UUID.class)),
                rs.getString("title"),
                rs.getString("body"),
                rs.getBoolean("published"),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant(),
                new Feedback(rs.getInt("helpful"), rs.getInt("unhelpful")),
                Optional.ofNullable(rs.getObject("thumbnail_updated_at", OffsetDateTime.class))
                        .map(OffsetDateTime::toInstant)
                        .orElse(null));
    }
}
