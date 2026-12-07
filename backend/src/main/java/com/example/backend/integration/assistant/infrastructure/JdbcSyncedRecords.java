package com.example.backend.integration.assistant.infrastructure;

import com.example.backend.integration.assistant.application.SyncedRecords;
import com.example.backend.integration.assistant.domain.AudienceKey;
import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.KnowledgeDocument;
import com.example.backend.integration.assistant.domain.SyncPlan;
import com.example.backend.platform.identity.domain.UserId;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSyncedRecords implements SyncedRecords {

    private final JdbcClient jdbc;

    JdbcSyncedRecords(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, String> documentDigests() {
        return jdbc
                .sql("SELECT document_id, digest FROM assistant_synced_documents")
                .query((rs, rowNum) -> Map.entry(rs.getString("document_id"), rs.getString("digest")))
                .list()
                .stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public List<Entitlement> entitlements() {
        return jdbc.sql("SELECT user_id, audience_key, valid_to FROM assistant_synced_entitlements")
                .query((rs, rowNum) -> new Entitlement(
                        new UserId(rs.getObject("user_id", UUID.class)),
                        new AudienceKey(rs.getString("audience_key")),
                        rs.getObject("valid_to", LocalDate.class)))
                .list();
    }

    @Override
    public void record(SyncPlan plan, Instant syncedAt) {
        OffsetDateTime at = syncedAt.atOffset(ZoneOffset.UTC);
        for (Entitlement revoked : plan.revoked()) {
            jdbc.sql("DELETE FROM assistant_synced_entitlements WHERE user_id = :user AND audience_key = :key")
                    .param("user", revoked.endUser().value())
                    .param("key", revoked.key().value())
                    .update();
        }
        for (String removed : plan.removedDocuments()) {
            jdbc.sql("DELETE FROM assistant_synced_documents WHERE document_id = :id")
                    .param("id", removed)
                    .update();
        }
        for (KnowledgeDocument changed : plan.changedDocuments()) {
            jdbc.sql("""
                            INSERT INTO assistant_synced_documents (document_id, digest, synced_at)
                            VALUES (:id, :digest, :at)
                            ON CONFLICT (document_id) DO UPDATE SET digest = EXCLUDED.digest, synced_at = EXCLUDED.synced_at
                            """)
                    .param("id", changed.id())
                    .param("digest", changed.digest())
                    .param("at", at)
                    .update();
        }
        for (Entitlement granted : plan.granted()) {
            jdbc.sql("""
                            INSERT INTO assistant_synced_entitlements (user_id, audience_key, valid_to, synced_at)
                            VALUES (:user, :key, :validTo, :at)
                            ON CONFLICT (user_id, audience_key)
                            DO UPDATE SET valid_to = EXCLUDED.valid_to, synced_at = EXCLUDED.synced_at
                            """)
                    .param("user", granted.endUser().value())
                    .param("key", granted.key().value())
                    .param("validTo", granted.validTo())
                    .param("at", at)
                    .update();
        }
    }
}
