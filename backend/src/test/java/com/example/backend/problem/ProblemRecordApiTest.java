package com.example.backend.problem;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ProblemRecordApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String projectKey = "";
    private String problem = "";
    private String incident = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("problem.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("problem.agent@example.com", "担当者", "AGENT");
        alice = signedIn("problem.alice@example.com", "アリス", "CUSTOMER");
        projectKey = "PR" + KEYS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "問題管理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        problem = submit(type("問題", "PROBLEM"), agent);
        incident = submit(type("障害", "INCIDENT"), alice);
    }

    @Test
    void agentsRecordTheRootCauseAndAWorkaround() {
        assertThat(get(recordOf(problem), agent)).bodyJson().isStrictlyEqualTo("""
                {"rootCause": "", "workaround": "", "knownError": false}""");

        MvcTestResult saved = put(
                recordOf(problem),
                Map.of("rootCause", " 証明書の期限切れ ", "workaround", "VPN を使わずに接続する", "knownError", true),
                agent);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"rootCause": "証明書の期限切れ", "workaround": "VPN を使わずに接続する", "knownError": true}""");
        assertThat(get(recordOf(problem), admin)).bodyJson().isStrictlyEqualTo(body(saved));

        assertThat(put(recordOf(problem), Map.of("rootCause", "", "workaround", "", "knownError", false), agent))
                .hasStatusOk();
        assertThat(get(recordOf(problem), agent)).bodyJson().isStrictlyEqualTo("""
                {"rootCause": "", "workaround": "", "knownError": false}""");
    }

    @Test
    void aKnownErrorNeedsAWorkaround() {
        assertThat(put(recordOf(problem), Map.of("rootCause", "不明", "workaround", " ", "knownError", true), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        recordOf(problem),
                        Map.of("rootCause", "x".repeat(10_001), "workaround", "", "knownError", false),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(recordOf(problem), agent))
                .bodyJson()
                .extractingPath("$.rootCause")
                .isEqualTo("");
    }

    @Test
    void onlyStaffRecordProblemsAndOnlyProblemsHaveARecord() {
        Map<String, Object> record = Map.of("rootCause", "", "workaround", "", "knownError", false);
        assertThat(get(recordOf(incident), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(recordOf(incident), record, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(recordOf(problem), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(recordOf(problem), record, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(recordOf(projectKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private static String recordOf(String key) {
        return "/api/requests/" + key + "/problem-record";
    }

    private String type(String name, String category) {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/request-types",
                Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String typeId, RequestPostProcessor as) {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "VPN につながらない", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
