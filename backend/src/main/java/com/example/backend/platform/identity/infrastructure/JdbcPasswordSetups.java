package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.PasswordSetups;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPasswordSetups implements PasswordSetups {

    private final JdbcClient jdbc;

    JdbcPasswordSetups(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void issue(UserId user, SecretToken token, Duration validity) {
        clear(user);
        jdbc.sql("""
                        INSERT INTO password_setup_tokens (token_hash, user_id, expires_at)
                        VALUES (:hash, :user, now() + make_interval(secs => :seconds))
                        """)
                .param("hash", token.hash())
                .param("user", user.value())
                .param("seconds", validity.toSeconds())
                .update();
    }

    @Override
    public Optional<UserId> findUser(SecretToken token) {
        return jdbc.sql("SELECT user_id FROM password_setup_tokens WHERE token_hash = :hash AND expires_at > now()")
                .param("hash", token.hash())
                .query(UUID.class)
                .optional()
                .map(UserId::new);
    }

    @Override
    public void clear(UserId user) {
        jdbc.sql("DELETE FROM password_setup_tokens WHERE user_id = :user")
                .param("user", user.value())
                .update();
    }
}
