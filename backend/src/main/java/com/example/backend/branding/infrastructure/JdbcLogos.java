package com.example.backend.branding.infrastructure;

import com.example.backend.branding.application.Logos;
import com.example.backend.branding.domain.Logo;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcLogos implements Logos {

    private final JdbcClient jdbc;

    JdbcLogos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Logo> find() {
        return jdbc.sql("SELECT image FROM tenant_logos")
                .query((row, number) -> Logo.of(row.getBytes("image")))
                .optional();
    }

    @Override
    public Optional<Instant> updatedAt() {
        return jdbc.sql("SELECT updated_at FROM tenant_logos")
                .query(OffsetDateTime.class)
                .optional()
                .map(OffsetDateTime::toInstant);
    }

    @Override
    public void save(Logo logo) {
        jdbc.sql("""
                        INSERT INTO tenant_logos (image) VALUES (:image)
                        ON CONFLICT (tenant_id) DO UPDATE SET image = EXCLUDED.image, updated_at = now()
                        """).param("image", logo.image()).update();
    }

    @Override
    public boolean delete() {
        return jdbc.sql("DELETE FROM tenant_logos").update() > 0;
    }
}
