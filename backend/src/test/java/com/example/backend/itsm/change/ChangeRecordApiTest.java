package com.example.backend.itsm.change;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ChangeRecordApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String change = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("change.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("change.agent@example.com", "担当者", "AGENT");
        alice = signedIn("change.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "CR" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "変更管理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        change = submit(type("サーバーの更新", "CHANGE", false));
    }

    @Test
    void agentsRecordTheKindOfAChangeAndHowToRollItBack() {
        assertThat(get(recordOf(change), agent)).bodyJson().isStrictlyEqualTo("""
                {"type": "NORMAL", "rollbackPlan": "", "review": null}""");

        MvcTestResult saved = put(recordOf(change), Map.of("type", "EMERGENCY", "rollbackPlan", " 前の版に戻す "), agent);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"type": "EMERGENCY", "rollbackPlan": "前の版に戻す", "review": null}""");
        assertThat(get(recordOf(change), admin)).bodyJson().isStrictlyEqualTo(body(saved));
        assertThat(put(recordOf(change), Map.of("type", "NORMAL", "rollbackPlan", "x".repeat(10_000)), agent))
                .hasStatusOk();
        assertThat(put(recordOf(change), Map.of("type", "NORMAL", "rollbackPlan", "x".repeat(10_001)), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(recordOf(change), Map.of("type", "STANDARD", "rollbackPlan", ""), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(recordOf(change), agent))
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("NORMAL");
    }

    @Test
    void aResolvedChangeIsReviewedWithItsResult() {
        assertThat(put(recordOf(change), Map.of("type", "NORMAL", "rollbackPlan", "前の版に戻す"), agent))
                .hasStatusOk();
        Map<String, Object> success = Map.of("result", "SUCCESS", "notes", "");
        assertThat(put(reviewOf(change), success, agent)).hasStatus(HttpStatus.CONFLICT);

        assertThat(transition(change, "RESOLVED", agent)).hasStatusOk();
        assertThat(put(reviewOf(change), Map.of("result", "FAILED", "notes", " "), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(reviewOf(change), Map.of("result", "PARTIAL", "notes", "x".repeat(10_001)), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(reviewOf(change), Map.of("result", "PARTIAL", "notes", "x".repeat(10_000)), agent))
                .hasStatusOk();
        assertThat(put(reviewOf(change), success, agent)).hasStatusOk();
        MvcTestResult reviewed = put(reviewOf(change), Map.of("result", "PARTIAL", "notes", " 一部のサーバーで戻した "), agent);

        assertThat(reviewed).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"type": "NORMAL", "rollbackPlan": "前の版に戻す",
                 "review": {"result": "PARTIAL", "notes": "一部のサーバーで戻した"}}""");
        assertThat(put(recordOf(change), Map.of("type", "EMERGENCY", "rollbackPlan", "前の版に戻す"), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.review.result")
                .isEqualTo("PARTIAL");
        assertThat(put(reviewOf(change), success, alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aReviewAloneStartsTheRecord() {
        assertThat(transition(change, "RESOLVED", agent)).hasStatusOk();

        assertThat(put(reviewOf(change), Map.of("result", "SUCCESS", "notes", "予定どおり"), agent))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                {"type": "NORMAL", "rollbackPlan": "", "review": {"result": "SUCCESS", "notes": "予定どおり"}}""");
    }

    @Test
    void aStandardChangeIsApprovedBeforehand() {
        askForApprovalOnArrival(supportDeskKey, List.of("change.admin@example.com"), admin);
        String standardType = type("証明書の更新", "CHANGE", true);
        assertThat(get("/api/support-desks/" + supportDeskKey + "/request-types", admin))
                .bodyJson()
                .extractingPath("$[?(@.name == '証明書の更新')].standardChange")
                .asArray()
                .containsExactly(true);

        MvcTestResult standard = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", standardType, "summary", "更新", "details", "", "answers", Map.of()),
                agent);
        MvcTestResult normal = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of(
                        "requestTypeId",
                        type("移行", "CHANGE", false),
                        "summary",
                        "移行",
                        "details",
                        "",
                        "answers",
                        Map.of()),
                agent);

        assertThat(standard).bodyJson().extractingPath("$.approval").isNull();
        assertThat(standard).bodyJson().extractingPath("$.status.name").isEqualTo("対応中");
        assertThat(normal).bodyJson().extractingPath("$.approval").isNotNull();
        String key = read(standard, "$.key");
        assertThat(get(recordOf(key), agent)).bodyJson().isStrictlyEqualTo("""
                {"type": "STANDARD", "rollbackPlan": "", "review": null}""");
        assertThat(put(recordOf(key), Map.of("type", "NORMAL", "rollbackPlan", ""), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(recordOf(key), Map.of("type", "STANDARD", "rollbackPlan", "古い証明書に戻す"), agent))
                .hasStatusOk();

        assertThat(put(typePath(standardType), typeBody("証明書の更新", "CHANGE", false), admin))
                .hasStatusOk();
        assertThat(get(recordOf(key), agent)).bodyJson().isStrictlyEqualTo("""
                {"type": "NORMAL", "rollbackPlan": "古い証明書に戻す", "review": null}""");
    }

    @Test
    void onlyAChangeRequestTypeIsAStandardChange() {
        assertThat(post(typesPath(), typeBody("相談", "SERVICE_REQUEST", true), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String standardType = type("証明書の更新", "CHANGE", true);
        assertThat(put(typePath(standardType), typeBody("証明書の更新", "INCIDENT", true), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void onlyStaffRecordChangesAndOnlyChangesHaveARecord() {
        String incident = submit(type("障害", "INCIDENT", false));
        Map<String, Object> record = Map.of("type", "NORMAL", "rollbackPlan", "");
        assertThat(get(recordOf(incident), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(recordOf(incident), record, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(recordOf(change), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(recordOf(change), record, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(recordOf(supportDeskKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);

        RequestPostProcessor outsider = signedIn("change.outsider@example.com", "部外", "AGENT");
        handOnlyTo(supportDeskKey, List.of("change.agent@example.com"), admin);
        assertThat(get(recordOf(change), outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(recordOf(change), record, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(transition(change, "RESOLVED", agent)).hasStatusOk();
        Map<String, Object> review = Map.of("result", "SUCCESS", "notes", "");
        assertThat(put(reviewOf(change), review, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(transition(incident, "RESOLVED", agent)).hasStatusOk();
        assertThat(put(reviewOf(incident), review, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(recordOf(change), agent)).hasStatusOk();
    }

    private static String recordOf(String key) {
        return "/api/requests/" + key + "/change-record";
    }

    private static String reviewOf(String key) {
        return recordOf(key) + "/review";
    }

    private String typesPath() {
        return "/api/support-desks/" + supportDeskKey + "/request-types";
    }

    private String typePath(String typeId) {
        return typesPath() + "/" + typeId;
    }

    private static Map<String, Object> typeBody(String name, String category, boolean standardChange) {
        Map<String, Object> body =
                new HashMap<>(Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()));
        body.put("standardChange", standardChange);
        return body;
    }

    private String type(String name, String category, boolean standardChange) {
        MvcTestResult created = post(typesPath(), typeBody(name, category, standardChange), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String typeId) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "作業", "details", "", "answers", Map.of()),
                agent);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
