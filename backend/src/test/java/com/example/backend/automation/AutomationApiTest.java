package com.example.backend.automation;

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

class AutomationApiTest extends ApiTest {

    private static final AtomicInteger PROJECTS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String projectKey = "";
    private String rules = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("auto.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("auto.agent@example.com", "担当者", "AGENT");
        alice = signedIn("auto.alice@example.com", "アリス", "CUSTOMER");
        projectKey = "AU" + PROJECTS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "自動化", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = requestType("相談");
        rules = "/api/projects/" + projectKey + "/automation/rules";
    }

    @Test
    void adminsCreateUpdateAndDeleteRules() {
        MvcTestResult created = post(
                rules,
                rule(" 受付 ", "REQUEST_CREATED", conditions(List.of(typeId), List.of("HIGH"), List.of()), comment("受付")),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        assertThat(created.getResponse().getHeader("Location")).isEqualTo(rules + "/" + id);
        assertThat(created).bodyJson().extractingPath("$.name").isEqualTo("受付");
        assertThat(created)
                .bodyJson()
                .extractingPath("$.conditions.requestTypes")
                .isEqualTo(List.of(typeId));
        assertThat(created).bodyJson().extractingPath("$.actions[0].type").isEqualTo("COMMENT");

        Map<String, Object> disabled = rule("受付", "STATUS_CHANGED", conditions(), Map.of("type", "ASSIGN"));
        disabled.put("enabled", false);
        MvcTestResult updated = put(rules + "/" + id, disabled, admin);
        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.enabled").isEqualTo(false);
        assertThat(updated).bodyJson().extractingPath("$.trigger").isEqualTo("STATUS_CHANGED");
        assertThat(readAll(get(rules, admin), "$[*].actions[0].type")).containsExactly("ASSIGN");

        assertThat(delete(rules + "/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get(rules, admin), "$[*].id")).isEmpty();
        assertThat(delete(rules + "/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(rules + "/" + id, disabled, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get(rules + "/" + id + "/runs", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void onlyAdminsManageRules() {
        Map<String, Object> body = rule("受付", "REQUEST_CREATED", conditions(), comment("受付"));
        assertThat(get(rules, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(rules, body, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(rules, body, alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void rulesNameOnlyThingsOfTheirProject() {
        String otherProject = "AU" + PROJECTS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", otherProject, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreignStatus = statusOf(otherProject, "RESOLVED");

        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), moveTo(foreignStatus)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        rules,
                        rule(
                                "x",
                                "REQUEST_CREATED",
                                conditions(List.of(), List.of(), List.of(foreignStatus)),
                                comment("x")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        rules,
                        rule(
                                "x",
                                "REQUEST_CREATED",
                                conditions(List.of(idOf("auto.agent@example.com")), List.of(), List.of()),
                                comment("x")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), assign("auto.alice@example.com")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions()), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        Object[] six = List.of(1, 2, 3, 4, 5, 6).stream().map(i -> comment("x")).toArray();
        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), six), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(rules, admin), "$[*].id")).isEmpty();

        String id = read(post(rules, rule("x", "REQUEST_CREATED", conditions(), comment("x")), admin), "$.id");
        assertThat(put(rules + "/" + id, rule("x", "REQUEST_CREATED", conditions(), moveTo(foreignStatus)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void newRequestsThatMatchAreAssignedPrioritisedAndAnswered() {
        String otherType = requestType("申請");
        String ruleId = read(
                post(
                        rules,
                        rule(
                                "相談の受付",
                                "REQUEST_CREATED",
                                conditions(List.of(typeId), List.of("MEDIUM"), List.of()),
                                assign("auto.agent@example.com"),
                                Map.of("type", "SET_PRIORITY", "priority", "HIGH"),
                                comment("受け付けました")),
                        admin),
                "$.id");

        String matching = submit(typeId);
        String other = submit(otherType);

        MvcTestResult request = get("/api/requests/" + matching, agent);
        assertThat(request).bodyJson().extractingPath("$.assignee.displayName").isEqualTo("担当者");
        assertThat(request).bodyJson().extractingPath("$.priority").isEqualTo("HIGH");
        assertThat(readAll(get("/api/requests/" + matching + "/activity", agent), "$[*].actor.name"))
                .containsExactly("相談の受付", "相談の受付", "相談の受付");
        MvcTestResult seenByReporter = get("/api/requests/" + matching + "/activity", alice);
        assertThat(readAll(seenByReporter, "$[*].actor.type")).containsExactly("RULE");
        assertThat(readAll(seenByReporter, "$[*].change.body")).containsExactly("受け付けました");
        assertThat(get("/api/requests/" + other, agent))
                .bodyJson()
                .extractingPath("$.assignee")
                .isNull();

        MvcTestResult runs = get(rules + "/" + ruleId + "/runs", admin);
        assertThat(readAll(runs, "$[*].requestKey")).containsExactly(matching);
        assertThat(readAll(runs, "$[*].outcome")).containsExactly("SUCCEEDED");
    }

    @Test
    void customerRepliesGetTheRequestAnAssignee() {
        post(rules, rule("返信を拾う", "CUSTOMER_REPLIED", conditions(), assign("auto.agent@example.com")), admin);
        String key = submit(typeId);

        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "教えてください", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(assigneeOf(key)).isEmpty();
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "社内で確認", "internal", true), agent))
                .hasStatus(HttpStatus.CREATED);

        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "こうです"), alice))
                .hasStatus(HttpStatus.CREATED);
        assertThat(assigneeOf(key)).containsExactly("担当者");
    }

    @Test
    void movesToTheCurrentStatusAreSkipped() {
        String ruleId = read(
                post(
                        rules,
                        rule(
                                "対応中のまま",
                                "STATUS_CHANGED",
                                conditions(),
                                moveTo(statusOf(projectKey, "IN_PROGRESS")),
                                comment("対応を始めました")),
                        admin),
                "$.id");
        String key = submit(typeId);

        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();

        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.type"))
                .containsExactly("STATUS_CHANGED", "COMMENTED");
        assertThat(readAll(get(rules + "/" + ruleId + "/runs", admin), "$[*].outcome"))
                .containsExactly("SUCCEEDED");
    }

    @Test
    void changesMadeByRulesDoNotSetOffRules() {
        post(rules, rule("記録", "STATUS_CHANGED", conditions(), comment("ステータスが変わりました")), admin);
        post(
                rules,
                rule(
                        "すぐ解決",
                        "STATUS_CHANGED",
                        conditions(List.of(), List.of(), List.of(statusOf(projectKey, "IN_PROGRESS"))),
                        moveTo(statusOf(projectKey, "RESOLVED"))),
                admin);
        String key = submit(typeId);

        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();

        assertThat(statusCategory(key)).isEqualTo("RESOLVED");
        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.type"))
                .containsExactly("STATUS_CHANGED", "COMMENTED", "STATUS_CHANGED");
    }

    @Test
    void aFailingRuleUndoesItsChangesAndRecordsWhy() {
        String ruleId = read(
                post(
                        rules,
                        rule(
                                "閉じる",
                                "STATUS_CHANGED",
                                conditions(),
                                comment("閉じます"),
                                moveTo(statusOf(projectKey, "CLOSED"))),
                        admin),
                "$.id");
        String key = submit(typeId);

        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();

        assertThat(statusCategory(key)).isEqualTo("IN_PROGRESS");
        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.type"))
                .containsExactly("STATUS_CHANGED");
        MvcTestResult runs = get(rules + "/" + ruleId + "/runs", admin);
        assertThat(readAll(runs, "$[*].outcome")).containsExactly("FAILED");
        assertThat(readAll(runs, "$[*].detail")).singleElement().asString().contains("cannot move");
    }

    @Test
    void disabledRulesDoNothing() {
        Map<String, Object> body = rule("受付", "REQUEST_CREATED", conditions(), comment("受け付けました"));
        body.put("enabled", false);
        String ruleId = read(post(rules, body, admin), "$.id");

        String key = submit(typeId);

        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*]"))
                .isEmpty();
        assertThat(readAll(get(rules + "/" + ruleId + "/runs", admin), "$[*]")).isEmpty();
    }

    private String requestType(String name) {
        MvcTestResult type = post(
                "/api/projects/" + projectKey + "/request-types",
                Map.of("name", name, "description", "", "fields", List.of()),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        return read(type, "$.id");
    }

    private String submit(String requestTypeId) {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", requestTypeId, "summary", "PC が動かない", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String statusOf(String project, String category) {
        return readAll(
                        get("/api/projects/" + project + "/workflow", admin),
                        "$.statuses[?(@.category == '" + category + "')].id")
                .getFirst();
    }

    private List<String> assigneeOf(String key) {
        return readAll(get("/api/requests/" + key, agent), "$..assignee.displayName");
    }

    private String statusCategory(String key) {
        return read(get("/api/requests/" + key, agent), "$.status.category");
    }

    private Map<String, Object> assign(String email) {
        return Map.of("type", "ASSIGN", "assignee", idOf(email));
    }

    private static Map<String, Object> moveTo(String status) {
        return Map.of("type", "MOVE_TO", "status", status);
    }

    private static Map<String, Object> comment(String body) {
        return Map.of("type", "COMMENT", "body", body, "internal", false);
    }

    private static Map<String, Object> conditions() {
        return conditions(List.of(), List.of(), List.of());
    }

    private static Map<String, Object> conditions(
            List<String> requestTypes, List<String> priorities, List<String> statuses) {
        return Map.of("requestTypes", requestTypes, "priorities", priorities, "statuses", statuses);
    }

    private static Map<String, Object> rule(
            String name, String trigger, Map<String, Object> conditions, Object... actions) {
        Map<String, Object> rule = new HashMap<>();
        rule.put("name", name);
        rule.put("enabled", true);
        rule.put("trigger", trigger);
        rule.put("conditions", conditions);
        rule.put("actions", List.of(actions));
        return rule;
    }
}
