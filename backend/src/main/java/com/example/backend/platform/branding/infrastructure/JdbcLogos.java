package com.example.backend.platform.branding.infrastructure;

import com.example.backend.platform.branding.application.Logos;
import com.example.backend.platform.branding.domain.Logo;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcLogos implements Logos {

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcLogos(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public Optional<Logo> find() {
        return jdbc.sql("SELECT image FROM logos")
                .query((row, number) -> Logo.of(row.getBytes("image")))
                .optional();
    }

    @Override
    public Optional<Instant> updatedAt() {
        return jdbc.sql("SELECT updated_at FROM logos")
                .query(OffsetDateTime.class)
                .optional()
                .map(OffsetDateTime::toInstant);
    }

    @Override
    public void save(Logo logo) {
        jdbc.sql("""
                        INSERT INTO logos (image) VALUES (:image)
                        ON CONFLICT (id) DO UPDATE SET image = EXCLUDED.image, updated_at = :now
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("image", logo.image())
                .update();
    }

    @Override
    public boolean delete() {
        return jdbc.sql("DELETE FROM logos").update() > 0;
    }
}
