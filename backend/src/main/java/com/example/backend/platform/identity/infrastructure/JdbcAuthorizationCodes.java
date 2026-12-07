package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.AuthorizationCodes;
import com.example.backend.platform.identity.domain.AuthorizationCode;
import com.example.backend.platform.identity.domain.CodeChallenge;
import com.example.backend.platform.identity.domain.OAuthClientId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAuthorizationCodes implements AuthorizationCodes {

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcAuthorizationCodes(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public void insert(SecretToken code, AuthorizationCode issued) {
        jdbc.sql("DELETE FROM oauth_codes WHERE expires_at <= :now")
                .param("now", OffsetDateTime.now(clock))
                .update();
        jdbc.sql("""
                        INSERT INTO oauth_codes (code_hash, client_id, user_id, redirect_uri, code_challenge, expires_at)
                        VALUES (:hash, :client, :user, :redirect, :challenge, :expires)
                        """)
                .param("hash", code.hash())
                .param("client", issued.client().value())
                .param("user", issued.user().value())
                .param("redirect", issued.redirectUri().toString())
                .param("challenge", issued.challenge().value())
                .param("expires", issued.expiresAt().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public Optional<AuthorizationCode> take(SecretToken presented) {
        return jdbc.sql("""
                        DELETE FROM oauth_codes WHERE code_hash = :hash
                        RETURNING client_id, user_id, redirect_uri, code_challenge, expires_at
                        """)
                .param("hash", presented.hash())
                .query(JdbcAuthorizationCodes::code)
                .optional();
    }

    private static AuthorizationCode code(ResultSet rs, int rowNum) throws SQLException {
        return new AuthorizationCode(
                new OAuthClientId(rs.getString("client_id")),
                new UserId(rs.getObject("user_id", UUID.class)),
                URI.create(rs.getString("redirect_uri")),
                new CodeChallenge(rs.getString("code_challenge")),
                rs.getObject("expires_at", OffsetDateTime.class).toInstant());
    }
}
