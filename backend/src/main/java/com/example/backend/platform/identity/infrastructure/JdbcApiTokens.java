package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.ApiTokens;
import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.ApiTokenId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcApiTokens implements ApiTokens {

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcApiTokens(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public List<ApiToken> findByUser(UserId user) {
        return jdbc.sql("""
                        SELECT id, name, created_at, last_used_at FROM api_tokens
                        WHERE user_id = :user ORDER BY id
                        """)
                .param("user", user.value())
                .query(JdbcApiTokens::token)
                .list();
    }

    @Override
    public ApiToken insert(UserId user, String name, SecretToken secret) {
        return jdbc.sql("""
                        INSERT INTO api_tokens (user_id, name, token_hash) VALUES (:user, :name, :hash)
                        RETURNING id, name, created_at, last_used_at
                        """)
                .param("user", user.value())
                .param("name", name)
                .param("hash", secret.hash())
                .query(JdbcApiTokens::token)
                .single();
    }

    @Override
    public boolean delete(UserId user, ApiTokenId id) {
        return jdbc.sql("DELETE FROM api_tokens WHERE id = :id AND user_id = :user")
                        .param("id", id.value())
                        .param("user", user.value())
                        .update()
                > 0;
    }

    @Override
    public Optional<UserId> use(SecretToken presented) {
        return jdbc.sql("UPDATE api_tokens SET last_used_at = :now WHERE token_hash = :hash RETURNING user_id")
                .param("now", OffsetDateTime.now(clock))
                .param("hash", presented.hash())
                .query(UUID.class)
                .optional()
                .map(UserId::new);
    }

    private static ApiToken token(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime lastUsed = rs.getObject("last_used_at", OffsetDateTime.class);
        return new ApiToken(
                new ApiTokenId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                lastUsed == null ? null : lastUsed.toInstant());
    }
}
