package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.ApiTokenUse;
import com.example.backend.platform.identity.application.ApiTokens;
import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.ApiTokenId;
import com.example.backend.platform.identity.domain.ApiTokenScope;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcApiTokens implements ApiTokens {

    private final JdbcClient jdbc;

    JdbcApiTokens(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ApiToken> findByUser(UserId user) {
        return jdbc.sql("""
                        SELECT id, name, scope, created_at, expires_at, last_used_at FROM api_tokens
                        WHERE user_id = :user ORDER BY id
                        """)
                .param("user", user.value())
                .query(JdbcApiTokens::token)
                .list();
    }

    @Override
    public ApiToken insert(
            UserId user, String name, ApiTokenScope scope, Instant createdAt, Instant expiresAt, SecretToken secret) {
        return jdbc.sql("""
                        INSERT INTO api_tokens (user_id, name, scope, created_at, expires_at, token_hash)
                        VALUES (:user, :name, :scope, :now, :expires, :hash)
                        RETURNING id, name, scope, created_at, expires_at, last_used_at
                        """)
                .param("user", user.value())
                .param("name", name)
                .param("scope", scope.name())
                .param("now", createdAt.atOffset(ZoneOffset.UTC))
                .param("expires", expiresAt.atOffset(ZoneOffset.UTC))
                .param("hash", secret.hash())
                .query(JdbcApiTokens::token)
                .single();
    }

    @Override
    public Optional<String> delete(UserId user, ApiTokenId id) {
        return jdbc.sql("DELETE FROM api_tokens WHERE id = :id AND user_id = :user RETURNING name")
                .param("id", id.value())
                .param("user", user.value())
                .query(String.class)
                .optional();
    }

    @Override
    public void deleteAll(UserId user) {
        jdbc.sql("DELETE FROM api_tokens WHERE user_id = :user")
                .param("user", user.value())
                .update();
    }

    @Override
    public void deleteExpired(UserId user, Instant now) {
        jdbc.sql("DELETE FROM api_tokens WHERE user_id = :user AND expires_at <= :now")
                .param("user", user.value())
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public Optional<ApiTokenUse> use(SecretToken presented, Instant now) {
        return jdbc.sql("""
                        UPDATE api_tokens SET last_used_at = :now
                        WHERE token_hash = :hash AND expires_at > :now
                        RETURNING user_id, scope
                        """)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .param("hash", presented.hash())
                .query((rs, rowNum) -> new ApiTokenUse(
                        new UserId(rs.getObject("user_id", UUID.class)), ApiTokenScope.valueOf(rs.getString("scope"))))
                .optional();
    }

    private static ApiToken token(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime lastUsed = rs.getObject("last_used_at", OffsetDateTime.class);
        return new ApiToken(
                new ApiTokenId(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                ApiTokenScope.valueOf(rs.getString("scope")),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
                lastUsed == null ? null : lastUsed.toInstant());
    }
}
