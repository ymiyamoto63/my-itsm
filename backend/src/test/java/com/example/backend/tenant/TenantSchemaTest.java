package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TenantSchemaTest extends ApiTest {

    private static final List<String> SHARED_TABLES = List.of("tenants", "flyway_schema_history");
    private static final Set<String> GLOBALLY_UNIQUE = Set.of(
            "alert_integrations.token_hash",
            "api_tokens.token_hash",
            "password_setup_tokens.token_hash",
            "request_webhooks.token_hash",
            "project_email_channels.address",
            "tenants.slug");
    private static final String CURRENT_TENANT = "(current_setting('app.tenant_id'::text))::uuid";
    private static final String TENANT_CONDITION = "(tenant_id = " + CURRENT_TENANT + ")";

    @Test
    void everyTableHoldsTheTenantOfItsRows() {
        var tables = jdbc.sql("""
                        SELECT c.relname
                        FROM pg_class c
                        JOIN pg_namespace n ON n.oid = c.relnamespace
                        LEFT JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname = 'tenant_id' AND NOT a.attisdropped
                        LEFT JOIN pg_attrdef d ON d.adrelid = c.oid AND d.adnum = a.attnum
                        WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                          AND c.relname <> ALL(:shared)
                          AND (a.attnum IS NULL OR NOT a.attnotnull OR a.atttypid <> 'uuid'::regtype
                               OR pg_get_expr(d.adbin, d.adrelid) IS DISTINCT FROM :current)
                        ORDER BY 1
                        """)
                .param("shared", SHARED_TABLES.toArray(String[]::new))
                .param("current", CURRENT_TENANT)
                .query(String.class)
                .list();

        assertThat(tables)
                .as("tables without a tenant_id that defaults to the current tenant")
                .isEmpty();
    }

    @Test
    void everyTableShowsAndTakesOnlyRowsOfTheCurrentTenant() {
        var tables = jdbc.sql("""
                        SELECT c.relname
                        FROM pg_class c
                        JOIN pg_namespace n ON n.oid = c.relnamespace
                        WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p')
                          AND c.relname <> ALL(:shared)
                          AND NOT (c.relrowsecurity AND c.relforcerowsecurity
                                   AND (SELECT count(*) FROM pg_policy p WHERE p.polrelid = c.oid AND p.polpermissive) = 1
                                   AND EXISTS (
                                       SELECT 1 FROM pg_policy p
                                       WHERE p.polrelid = c.oid AND p.polcmd = '*' AND p.polpermissive
                                         AND p.polroles = ARRAY[0::oid]
                                         AND pg_get_expr(p.polqual, p.polrelid) = :condition
                                         AND pg_get_expr(p.polwithcheck, p.polrelid) = :condition))
                        ORDER BY 1
                        """)
                .param("shared", SHARED_TABLES.toArray(String[]::new))
                .param("condition", TENANT_CONDITION)
                .query(String.class)
                .list();

        assertThat(tables)
                .as("tables whose row level security does not keep each tenant to its own rows")
                .isEmpty();
    }

    @Test
    void foreignKeysPointInsideTheSameTenant() {
        var foreignKeys = jdbc.sql("""
                        SELECT k.conrelid::regclass || '.' || k.conname
                        FROM pg_constraint k
                        JOIN pg_namespace n ON n.oid = k.connamespace
                        WHERE k.contype = 'f' AND n.nspname = 'public'
                          AND k.confrelid <> 'tenants'::regclass
                          AND NOT (
                              (SELECT attnum FROM pg_attribute WHERE attrelid = k.conrelid AND attname = 'tenant_id')
                                  = ANY(k.conkey)
                              AND (SELECT attnum FROM pg_attribute WHERE attrelid = k.confrelid AND attname = 'tenant_id')
                                  = ANY(k.confkey)
                              AND array_position(k.conkey,
                                      (SELECT attnum FROM pg_attribute WHERE attrelid = k.conrelid AND attname = 'tenant_id'))
                                  = array_position(k.confkey,
                                      (SELECT attnum FROM pg_attribute WHERE attrelid = k.confrelid AND attname = 'tenant_id')))
                        ORDER BY 1
                        """).query(String.class).list();

        assertThat(foreignKeys)
                .as("foreign keys that could point at a row of another tenant")
                .isEmpty();
    }

    @Test
    void uniqueValuesAreUniqueInsideATenant() {
        var indexes = jdbc.sql("""
                        SELECT c.relname || '.' || ic.relname
                        FROM pg_index i
                        JOIN pg_class c ON c.oid = i.indrelid
                        JOIN pg_class ic ON ic.oid = i.indexrelid
                        JOIN pg_namespace n ON n.oid = c.relnamespace
                        WHERE n.nspname = 'public' AND i.indisunique
                          AND c.relname <> 'flyway_schema_history'
                          AND NOT EXISTS (
                              SELECT 1
                              FROM pg_attribute a
                              WHERE a.attrelid = i.indrelid AND a.attnum = ANY(i.indkey)
                                AND (a.attname = 'tenant_id'
                                     OR EXISTS (SELECT 1 FROM pg_constraint k
                                                WHERE k.conrelid = i.indrelid AND k.contype = 'f'
                                                  AND k.confrelid <> 'tenants'::regclass
                                                  AND a.attnum = ANY(k.conkey))))
                          AND NOT (i.indisprimary AND i.indnatts = 1
                                   AND EXISTS (SELECT 1 FROM pg_attribute a
                                               WHERE a.attrelid = i.indrelid AND a.attnum = i.indkey[0]
                                                 AND a.atttypid = 'uuid'::regtype))
                          AND NOT (i.indnatts = 1 AND i.indexprs IS NULL
                                   AND c.relname || '.' || (SELECT a.attname FROM pg_attribute a
                                                            WHERE a.attrelid = i.indrelid AND a.attnum = i.indkey[0])
                                       = ANY(:globallyUnique))
                        ORDER BY 1
                        """)
                .param("globallyUnique", GLOBALLY_UNIQUE.toArray(String[]::new))
                .query(String.class)
                .list();

        assertThat(indexes)
                .as("unique indexes that make a value unique across tenants")
                .isEmpty();
    }
}
