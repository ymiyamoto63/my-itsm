package com.example.backend.dataexport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.tenant.domain.TenantId;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TenantExportApiTest extends ApiTest {

    private String slug;
    private TenantId tenant;
    private String adminEmail;
    private RequestPostProcessor admin;
    private RequestPostProcessor agent;

    @BeforeEach
    void setUp() {
        String run = UUID.randomUUID().toString().substring(0, 8);
        slug = "export" + run;
        tenant = createTenant(slug);
        adminEmail = "export.admin" + run + "@example.com";
        admin = signedInAt(tenant, slug, adminEmail, "書き出し 管理者", "ADMIN");
        agent = signedInAt(tenant, slug, "export.agent" + run + "@example.com", "書き出し 担当者", "AGENT");
        signedIn("export.elsewhere" + run + "@example.com", "別の 管理者", "ADMIN");
    }

    @Test
    void administratorsDownloadEveryRowOfTheirTenantWithoutSecrets() throws IOException {
        assertThat(post("/api/projects", Map.of("key", "EXP", "name", "書き出し", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String token = read(post("/api/account/tokens", Map.of("name", "連携"), admin), "$.secret");

        MvcTestResult exported = get("/api/settings/export", admin);

        assertThat(exported).hasStatusOk().hasContentType("application/zip");
        assertThat(exported.getResponse().getHeader("Content-Disposition")).contains(slug + "-export.zip");
        Map<String, List<String>> tables = unzip(exported.getResponse().getContentAsByteArray());
        assertThat(tables.keySet()).isEqualTo(rowsByTable(tenant).keySet());
        rowsByTable(tenant)
                .forEach(
                        (table, rows) -> assertThat(tables.get(table)).as(table).hasSize(rows.intValue()));
        assertThat(tables.get("users")).anySatisfy(row -> assertThat(row).contains(adminEmail));
        assertThat(tables.get("service_projects"))
                .anySatisfy(row -> assertThat(row).contains("\"EXP\""));
        assertThat(tables.values().stream().flatMap(List::stream))
                .allSatisfy(row -> assertThat(JsonPath.<String>read(row, "$.tenant_id"))
                        .isEqualTo(tenant.value().toString()))
                .noneSatisfy(row -> assertThat(row).contains("password_hash"))
                .noneSatisfy(row -> assertThat(row).contains("token_hash"))
                .noneSatisfy(row -> assertThat(row).contains(token));
        assertThat(JsonPath.<List<String>>read(body(get("/api/audit-log", admin)), "$.entries[*].action"))
                .contains("TENANT_EXPORTED");
    }

    @Test
    void everyCredentialIsKeptOnlyAsAHashThatTheExportLeavesOut() {
        assertThat(jdbc.sql("""
                        SELECT table_name || '.' || column_name
                        FROM information_schema.columns
                        WHERE table_schema = 'public'
                            AND column_name ~ '(password|secret|token|credential)'
                            AND column_name NOT LIKE '%\\_hash'
                        """).query(String.class).list()).isEmpty();
    }

    @Test
    void onlyAdministratorsDownloadTheData() {
        assertThat(get("/api/settings/export", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/settings/export", inTenant(slug))).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(JsonPath.<List<String>>read(body(get("/api/audit-log", admin)), "$.entries[*].action"))
                .doesNotContain("TENANT_EXPORTED");
    }

    private static Map<String, List<String>> unzip(byte[] zip) throws IOException {
        Map<String, List<String>> tables = new TreeMap<>();
        try (ZipInputStream entries = new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.UTF_8)) {
            for (ZipEntry entry = entries.getNextEntry(); entry != null; entry = entries.getNextEntry()) {
                String text = new String(entries.readAllBytes(), StandardCharsets.UTF_8);
                tables.put(
                        entry.getName().replace(".jsonl", ""), text.isEmpty() ? List.of() : List.of(text.split("\n")));
            }
        }
        return tables;
    }
}
