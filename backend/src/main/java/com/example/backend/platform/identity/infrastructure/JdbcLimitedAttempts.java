package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.LimitedAttempts;
import com.example.backend.platform.identity.domain.AttemptKind;
import java.time.OffsetDateTime;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcLimitedAttempts implements LimitedAttempts {

    private final JdbcClient jdbc;

    JdbcLimitedAttempts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void lock(AttemptKind kind, String account, String clientAddress) {
        Stream.of(kind.name() + " account " + account, kind.name() + " address " + clientAddress)
                .sorted()
                .forEach(key -> jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))")
                        .param("key", key)
                        .query((rs, rowNum) -> rowNum)
                        .list());
    }

    @Override
    public long countByAccount(AttemptKind kind, String account, OffsetDateTime since) {
        return jdbc.sql("""
                        SELECT count(*) FROM limited_attempts
                        WHERE kind = :kind AND account = :account AND attempted_at > :since
                        """)
                .param("kind", kind.name())
                .param("account", account)
                .param("since", since)
                .query(Long.class)
                .single();
    }

    @Override
    public long countByClientAddress(AttemptKind kind, String clientAddress, OffsetDateTime since) {
        return jdbc.sql("""
                        SELECT count(*) FROM limited_attempts
                        WHERE kind = :kind AND client_address = :clientAddress AND attempted_at > :since
                        """)
                .param("kind", kind.name())
                .param("clientAddress", clientAddress)
                .param("since", since)
                .query(Long.class)
                .single();
    }

    @Override
    public void add(AttemptKind kind, String account, String clientAddress, OffsetDateTime at) {
        jdbc.sql("""
                        INSERT INTO limited_attempts (kind, account, client_address, attempted_at)
                        VALUES (:kind, :account, :clientAddress, :at)
                        """)
                .param("kind", kind.name())
                .param("account", account)
                .param("clientAddress", clientAddress)
                .param("at", at)
                .update();
    }

    @Override
    public void forget(AttemptKind kind, String account) {
        jdbc.sql("DELETE FROM limited_attempts WHERE kind = :kind AND account = :account")
                .param("kind", kind.name())
                .param("account", account)
                .update();
    }

    @Override
    public void deleteBefore(OffsetDateTime cutoff) {
        jdbc.sql("DELETE FROM limited_attempts WHERE attempted_at <= :cutoff")
                .param("cutoff", cutoff)
                .update();
    }
}
