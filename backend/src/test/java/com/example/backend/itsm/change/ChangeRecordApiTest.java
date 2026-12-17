package com.example.backend.itsm.change;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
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
    private String itServiceKey = "";
    private String change = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("change.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("change.agent@example.com", "担当者", "AGENT");
        alice = signedIn("change.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "CR" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "変更管理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        change = submit(type("サーバーの更新", "CHANGE", false), agent);
    }

    @Test
    @Requirement(id = "R69-0-332")
    void agentsRecordTheKindOfAChangeAndHowToRollItBack() {
        assertThat(get(recordOf(change), agent)).bodyJson().isStrictlyEqualTo("""
                {"type": "NORMAL", "plan": null, "rollbackPlan": "", "review": null}""");

        MvcTestResult saved = put(recordOf(change), Map.of("type", "EMERGENCY", "rollbackPlan", " 前の版に戻す "), agent);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"type": "EMERGENCY", "plan": null, "rollbackPlan": "前の版に戻す", "review": null}""");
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
    @Requirement(id = "R65-4-1", value = "変更の種類・リスク・実施の時間帯・切り戻し計画は 1 つの「変更」の記録で、一緒に保存して読める")
    void oneChangeRecordHoldsItsKindPlanAndRollback() {
        Map<String, Object> plan =
                Map.of("risk", "HIGH", "start", "2031-02-01T01:00:00Z", "end", "2031-02-01T03:00:00Z");

        MvcTestResult saved =
                put(recordOf(change), Map.of("type", "EMERGENCY", "rollbackPlan", "前の版に戻す", "plan", plan), agent);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"type": "EMERGENCY",
                 "plan": {"risk": "HIGH", "start": "2031-02-01T01:00:00Z", "end": "2031-02-01T03:00:00Z"},
                 "rollbackPlan": "前の版に戻す", "review": null}""");
        assertThat(get(recordOf(change), agent)).bodyJson().isStrictlyEqualTo(body(saved));
        Map<String, Object> withoutPlan = new HashMap<>(Map.of("type", "EMERGENCY", "rollbackPlan", "前の版に戻す"));
        withoutPlan.put("plan", null);
        assertThat(put(recordOf(change), withoutPlan, agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.plan")
                .isNull();
    }

    @Test
    @Requirement(id = "R69-0-333", value = "解決にした変更には、実施後のレビューとして結果 (成功・一部失敗・失敗) と振り返りを残せ、成功でなければ振り返りが要る")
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
                {"type": "NORMAL", "plan": null, "rollbackPlan": "前の版に戻す",
                 "review": {"result": "PARTIAL", "notes": "一部のサーバーで戻した"}}""");
        assertThat(put(recordOf(change), Map.of("type", "EMERGENCY", "rollbackPlan", "前の版に戻す"), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.review.result")
                .isEqualTo("PARTIAL");
        assertThat(put(reviewOf(change), success, alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-333")
    void aReviewAloneStartsTheRecord() {
        assertThat(transition(change, "RESOLVED", agent)).hasStatusOk();

        assertThat(put(reviewOf(change), Map.of("result", "SUCCESS", "notes", "予定どおり"), agent))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                {"type": "NORMAL", "plan": null, "rollbackPlan": "", "review": {"result": "SUCCESS", "notes": "予定どおり"}}""");
    }

    @Test
    @Requirement(id = "R69-0-332", value = "標準変更のリクエストタイプの変更だけが種類「標準」になり、承認を待たずに対応中から始まる")
    void aStandardChangeIsApprovedBeforehand() {
        askForApprovalOnArrival(itServiceKey, List.of("change.admin@example.com"), admin);
        String standardType = type("証明書の更新", "CHANGE", true);
        assertThat(get("/api/services/" + itServiceKey + "/request-types", admin))
                .bodyJson()
                .extractingPath("$[?(@.name == '証明書の更新')].standardChange")
                .asArray()
                .containsExactly(true);

        MvcTestResult standard = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", standardType, "summary", "更新", "details", "", "answers", Map.of()),
                agent);
        MvcTestResult normal = post(
                "/api/services/" + itServiceKey + "/requests",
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
                {"type": "STANDARD", "plan": null, "rollbackPlan": "", "review": null}""");
        assertThat(put(recordOf(key), Map.of("type", "NORMAL", "rollbackPlan", ""), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(recordOf(key), Map.of("type", "STANDARD", "rollbackPlan", "古い証明書に戻す"), agent))
                .hasStatusOk();

        assertThat(put(typePath(standardType), typeBody("証明書の更新", "CHANGE", false), admin))
                .hasStatusOk();
        assertThat(get(recordOf(key), agent)).bodyJson().isStrictlyEqualTo("""
                {"type": "NORMAL", "plan": null, "rollbackPlan": "古い証明書に戻す", "review": null}""");
    }

    @Test
    @Requirement(id = "R69-0-332")
    void onlyAChangeRequestTypeIsAStandardChange() {
        assertThat(post(typesPath(), typeBody("相談", "SERVICE_REQUEST", true), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String standardType = type("証明書の更新", "CHANGE", true);
        assertThat(put(typePath(standardType), typeBody("証明書の更新", "INCIDENT", true), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-334", value = "変更の記録はスタッフだけが扱え、変更でない依頼には無い")
    void onlyStaffRecordChangesAndOnlyChangesHaveARecord() {
        String incident = submit(type("障害", "INCIDENT", false), alice);
        Map<String, Object> record = Map.of("type", "NORMAL", "rollbackPlan", "");
        assertThat(get(recordOf(incident), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(recordOf(incident), record, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(recordOf(change), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(recordOf(change), record, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(recordOf(itServiceKey + "-999"), agent)).hasStatus(HttpStatus.NOT_FOUND);

        RequestPostProcessor outsider = signedIn("change.outsider@example.com", "部外", "AGENT");
        handOnlyTo(itServiceKey, List.of("change.agent@example.com"), admin);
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
        return "/api/services/" + itServiceKey + "/request-types";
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

    private String submit(String typeId, RequestPostProcessor reporter) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "作業", "details", "", "answers", Map.of()),
                reporter);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
