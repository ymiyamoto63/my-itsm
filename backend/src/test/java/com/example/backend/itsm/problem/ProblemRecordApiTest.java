package com.example.backend.itsm.problem;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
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
    private String supportDeskKey = "";
    private String problem = "";
    private String incident = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("problem.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("problem.agent@example.com", "担当者", "AGENT");
        alice = signedIn("problem.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "PR" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "問題管理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        problem = submit(type("問題", "PROBLEM"), agent);
        incident = submit(type("障害", "INCIDENT"), alice);
    }

    @Test
    void agentsRecordTheRootCauseAndAWorkaround() {
        assertThat(get(recordOf(problem), agent)).bodyJson().isStrictlyEqualTo("""
                {"rootCause": "", "workaround": "", "knownError": false, "fixChange": null}""");

        MvcTestResult saved = put(
                recordOf(problem),
                Map.of("rootCause", " 証明書の期限切れ ", "workaround", "VPN を使わずに接続する", "knownError", true),
                agent);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"rootCause": "証明書の期限切れ", "workaround": "VPN を使わずに接続する", "knownError": true, "fixChange": null}""");
        assertThat(get(recordOf(problem), admin)).bodyJson().isStrictlyEqualTo(body(saved));

        assertThat(put(recordOf(problem), Map.of("rootCause", "", "workaround", "", "knownError", false), agent))
                .hasStatusOk();
        assertThat(get(recordOf(problem), agent)).bodyJson().isStrictlyEqualTo("""
                {"rootCause": "", "workaround": "", "knownError": false, "fixChange": null}""");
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
        assertThat(get(recordOf(supportDeskKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aProblemPointsAtTheChangeThatFixesIt() {
        String change = submit(type("変更", "CHANGE"), agent);
        assertThat(put(recordOf(problem), record("", "", false, change), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.fixChange")
                .isEqualTo(change);
        assertThat(get(recordOf(problem), agent))
                .bodyJson()
                .extractingPath("$.fixChange")
                .isEqualTo(change);

        String otherSupportDesk = supportDeskKey + "X";
        assertThat(post("/api/support-desks", Map.of("key", otherSupportDesk, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String elsewhere = submitIn(otherSupportDesk, typeIn(otherSupportDesk, "変更", "CHANGE"), agent);
        for (String notAChangeHere : List.of(incident, elsewhere, supportDeskKey + "-999")) {
            assertThat(put(recordOf(problem), record("", "", false, notAChangeHere), agent))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(get(recordOf(problem), agent))
                .bodyJson()
                .extractingPath("$.fixChange")
                .isEqualTo(change);

        assertThat(put(recordOf(problem), record("", "", false, null), agent)).hasStatusOk();
        assertThat(get(recordOf(problem), agent))
                .bodyJson()
                .extractingPath("$.fixChange")
                .isNull();
    }

    @Test
    void agentsFindKnownErrorsByTheirWords() {
        String change = submit(type("変更", "CHANGE"), agent);
        String unknown = submit(type("問題 2", "PROBLEM"), agent);
        String word = "固有語" + supportDeskKey;
        assertThat(put(recordOf(problem), record("証明書の期限切れ", word + " の回避策", true, change), agent))
                .hasStatusOk();
        assertThat(put(recordOf(unknown), record(word, "", false, null), agent)).hasStatusOk();

        assertThat(get("/api/known-errors?q=" + word, agent))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                [{"key": "%s", "summary": "VPN につながらない",
                  "status": {"name": "サポート待ち", "category": "WAITING_FOR_SUPPORT"},
                  "rootCause": "証明書の期限切れ", "workaround": "%s の回避策",
                  "fixChange": {"key": "%s", "summary": "VPN につながらない",
                                "status": {"name": "サポート待ち", "category": "WAITING_FOR_SUPPORT"}}}]
                """.formatted(problem, word, change));
        assertThat(get("/api/known-errors?q=" + word + " 期限切れ", agent))
                .bodyJson()
                .extractingPath("$[*].key")
                .asArray()
                .containsExactly(problem);
        assertThat(get("/api/known-errors?q=" + word + " 見つからない", agent))
                .bodyJson()
                .isStrictlyEqualTo("[]");
        assertThat(body(get("/api/known-errors", agent))).contains(problem);
        assertThat(get("/api/known-errors", alice)).hasStatus(HttpStatus.FORBIDDEN);

        RequestPostProcessor outsider = signedIn("problem.outsider@example.com", "部外", "AGENT");
        handOnlyTo(supportDeskKey, List.of("problem.agent@example.com"), admin);
        assertThat(get("/api/known-errors?q=" + word, outsider)).bodyJson().isStrictlyEqualTo("[]");
        assertThat(get("/api/known-errors?q=" + word, agent))
                .bodyJson()
                .extractingPath("$[*].key")
                .asArray()
                .containsExactly(problem);
    }

    private static Map<String, Object> record(
            String rootCause, String workaround, boolean knownError, @Nullable String fixChange) {
        Map<String, Object> record =
                new HashMap<>(Map.of("rootCause", rootCause, "workaround", workaround, "knownError", knownError));
        record.put("fixChange", fixChange);
        return record;
    }

    private static String recordOf(String key) {
        return "/api/requests/" + key + "/problem-record";
    }

    private String type(String name, String category) {
        return typeIn(supportDeskKey, name, category);
    }

    private String typeIn(String supportDesk, String name, String category) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDesk + "/request-types",
                Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String typeId, RequestPostProcessor as) {
        return submitIn(supportDeskKey, typeId, as);
    }

    private String submitIn(String supportDesk, String typeId, RequestPostProcessor as) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDesk + "/requests",
                Map.of("requestTypeId", typeId, "summary", "VPN につながらない", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
