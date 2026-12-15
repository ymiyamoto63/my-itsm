package com.example.backend.itsm.problem;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.itsm.problem.application.ProblemDesk;
import java.time.Duration;
import java.util.ArrayList;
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
    private String itServiceKey = "";
    private String problem = "";
    private String incident = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("problem.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("problem.agent@example.com", "担当者", "AGENT");
        alice = signedIn("problem.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "PR" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "問題管理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        problem = submit(type("問題", "PROBLEM"), agent);
        incident = submit(type("障害", "INCIDENT"), alice);
    }

    @Test
    @Requirement(id = "R69-0-348", value = "スタッフは問題の依頼に根本原因と回避策を記録し、既知のエラーにできる")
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
    @Requirement(id = "R69-0-349", value = "既知のエラーには回避策が要り、根本原因と回避策はそれぞれ 10000 文字まで")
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
    @Requirement(id = "R69-0-350", value = "問題の記録はスタッフだけが扱え、問題でない依頼には無い")
    void onlyStaffRecordProblemsAndOnlyProblemsHaveARecord() {
        Map<String, Object> record = Map.of("rootCause", "", "workaround", "", "knownError", false);
        assertThat(get(recordOf(incident), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(recordOf(incident), record, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(recordOf(problem), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(recordOf(problem), record, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(recordOf(itServiceKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-351", value = "スタッフは既知のエラーを語で探し、恒久対策の変更とそのステータスとともに見られ、担当しないサービスのものは出ない")
    void agentsFindKnownErrorsByTheirWords() {
        String change = submit(type("変更", "CHANGE"), agent);
        String unknown = submit(type("問題 2", "PROBLEM"), agent);
        String word = "固有語" + itServiceKey;
        assertThat(put(recordOf(problem), record("証明書の期限切れ", word + " の回避策", true), agent))
                .hasStatusOk();
        assertThat(post(
                        "/api/requests/" + problem + "/links",
                        Map.of("kind", "FIXED_BY", "target", change, "closeAsDuplicate", false),
                        agent))
                .hasStatusOk();
        assertThat(put(recordOf(unknown), record(word, "", false), agent)).hasStatusOk();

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
        handOnlyTo(itServiceKey, List.of("problem.agent@example.com"), admin);
        assertThat(get("/api/known-errors?q=" + word, outsider)).bodyJson().isStrictlyEqualTo("[]");
        assertThat(get("/api/known-errors?q=" + word, agent))
                .bodyJson()
                .extractingPath("$[*].key")
                .asArray()
                .containsExactly(problem);
    }

    @Test
    @Requirement(id = "R69-0-409", value = "既知のエラーの一覧は新しい問題から 50 件まで")
    void theKnownErrorsListShowsTheNewestFifty() {
        String typeId = type("問題 一覧", "PROBLEM");
        String word = "一覧語" + itServiceKey;
        List<String> created = new ArrayList<>();
        for (int i = 0; i <= ProblemDesk.KNOWN_ERROR_LIMIT; i++) {
            time.advance(Duration.ofSeconds(1));
            String key = submit(typeId, agent);
            assertThat(put(recordOf(key), record("原因 " + i, word + " の回避策 " + i, true), agent))
                    .hasStatusOk();
            created.add(key);
            if (i == ProblemDesk.KNOWN_ERROR_LIMIT - 1) {
                assertThat(readAll(get("/api/known-errors?q=" + word, agent), "$[*].key"))
                        .containsExactlyElementsOf(created.reversed());
            }
        }

        assertThat(readAll(get("/api/known-errors?q=" + word, agent), "$[*].key"))
                .containsExactlyElementsOf(created.reversed().subList(0, ProblemDesk.KNOWN_ERROR_LIMIT));
    }

    private static Map<String, Object> record(String rootCause, String workaround, boolean knownError) {
        return Map.of("rootCause", rootCause, "workaround", workaround, "knownError", knownError);
    }

    private static String recordOf(String key) {
        return "/api/requests/" + key + "/problem-record";
    }

    private String type(String name, String category) {
        return typeIn(itServiceKey, name, category);
    }

    private String typeIn(String itService, String name, String category) {
        MvcTestResult created = post(
                "/api/services/" + itService + "/request-types",
                Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String typeId, RequestPostProcessor as) {
        return submitIn(itServiceKey, typeId, as);
    }

    private String submitIn(String itService, String typeId, RequestPostProcessor as) {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", "VPN につながらない", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
