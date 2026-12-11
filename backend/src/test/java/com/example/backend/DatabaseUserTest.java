package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DatabaseUserTest extends ApiTest {

    @Test
    void theApplicationConnectsAsAUserThatOwnsNothing() {
        var role = jdbc.sql("""
                        SELECT r.rolsuper, r.rolbypassrls, r.rolcreaterole,
                               (SELECT count(*) FROM pg_tables WHERE schemaname = 'public' AND tableowner = current_user)
                                   AS owned,
                               pg_has_role(current_user,
                                           (SELECT tableowner FROM pg_tables WHERE tablename = 'service_requests'),
                                           'MEMBER') AS owner_member,
                               has_table_privilege('flyway_schema_history', 'SELECT') AS reads_migrations,
                               has_table_privilege('audit_entries', 'INSERT') AS appends_audit,
                               has_table_privilege('audit_entries', 'UPDATE') AS rewrites_audit,
                               has_table_privilege('audit_entries', 'DELETE') AS deletes_audit,
                               has_table_privilege('audit_entries', 'TRUNCATE') AS truncates_audit
                        FROM pg_roles r
                        WHERE r.rolname = current_user
                        """).query().singleRow();

        assertThat(role)
                .containsEntry("rolsuper", false)
                .containsEntry("rolbypassrls", false)
                .containsEntry("rolcreaterole", false)
                .containsEntry("owned", 0L)
                .containsEntry("owner_member", false)
                .containsEntry("reads_migrations", false)
                .containsEntry("appends_audit", true)
                .containsEntry("rewrites_audit", false)
                .containsEntry("deletes_audit", false)
                .containsEntry("truncates_audit", false);
    }
}
