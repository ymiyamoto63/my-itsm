package com.example.backend.request.infrastructure;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.application.Satisfactions;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.Satisfaction;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSatisfactions implements Satisfactions {

    private final JdbcClient jdbc;

    JdbcSatisfactions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Satisfaction> find(RequestId request) {
        return jdbc.sql("SELECT rating, comment, rated_at FROM satisfaction_ratings WHERE request_id = :request")
                .param("request", request.value())
                .query((rs, rowNum) -> new Satisfaction(
                        rs.getInt("rating"),
                        rs.getString("comment"),
                        rs.getObject("rated_at", OffsetDateTime.class).toInstant()))
                .optional();
    }

    @Override
    public Map<RequestId, Satisfaction> findByRequests(List<RequestId> requests) {
        UUID[] ids = requests.stream().map(RequestId::value).toArray(UUID[]::new);
        return jdbc
                .sql("SELECT request_id, rating, comment, rated_at FROM satisfaction_ratings"
                        + " WHERE request_id = ANY(:requests)")
                .param("requests", ids)
                .query((rs, rowNum) -> Map.entry(
                        new RequestId(rs.getObject("request_id", UUID.class)),
                        new Satisfaction(
                                rs.getInt("rating"),
                                rs.getString("comment"),
                                rs.getObject("rated_at", OffsetDateTime.class).toInstant())))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public void save(RequestId request, UserId rater, Satisfaction satisfaction) {
        jdbc.sql("""
                        INSERT INTO satisfaction_ratings (request_id, rater_id, rating, comment, rated_at)
                        VALUES (:request, :rater, :rating, :comment, :ratedAt)
                        ON CONFLICT (request_id) DO UPDATE
                        SET rater_id = EXCLUDED.rater_id, rating = EXCLUDED.rating,
                            comment = EXCLUDED.comment, rated_at = EXCLUDED.rated_at
                        """)
                .param("request", request.value())
                .param("rater", rater.value())
                .param("rating", satisfaction.rating())
                .param("comment", satisfaction.comment())
                .param("ratedAt", OffsetDateTime.ofInstant(satisfaction.ratedAt(), ZoneOffset.UTC))
                .update();
    }
}
