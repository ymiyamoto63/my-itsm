package com.example.backend.integration.automation;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.integration.automation.application.RuleClock;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AutomationApiTest extends ApiTest {

    private static final AtomicInteger SUPPORT_DESKS = new AtomicInteger();

    @Autowired
    private RuleClock clock;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String rules = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("auto.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("auto.agent@example.com", "担当者", "AGENT");
        alice = signedIn("auto.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = "AU" + SUPPORT_DESKS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "自動化", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = requestType("相談");
        rules = "/api/support-desks/" + supportDeskKey + "/automation/rules";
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
    void rulesNameOnlyThingsOfTheirSupportDesk() {
        String otherSupportDesk = "AU" + SUPPORT_DESKS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", otherSupportDesk, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreignStatus = statusOf(otherSupportDesk, "RESOLVED");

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
    void commentsPriorityAndAssigneeChangesSetOffRules() {
        post(rules, rule("コメントを拾う", "COMMENT_ADDED", conditions(), assign("auto.agent@example.com")), admin);
        post(rules, rule("優先度の記録", "PRIORITY_CHANGED", conditions(), internalComment("優先度が変わりました")), admin);
        post(rules, rule("担当の記録", "ASSIGNEE_CHANGED", conditions(), internalComment("担当が変わりました")), admin);
        String key = submit(typeId);

        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "社内で確認", "internal", true), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(assigneeOf(key)).containsExactly("担当者");
        assertThat(put("/api/requests/" + key + "/priority", Map.of("priority", "HIGH"), agent))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("auto.admin@example.com")),
                        agent))
                .hasStatusOk();

        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.body"))
                .containsExactly("社内で確認", "優先度が変わりました", "担当が変わりました");
    }

    @Test
    void rulesCanWaitForALabelAWorkCategoryAndNoAssignee() {
        Map<String, Object> conditions = narrowed(
                List.of(), List.of(), List.of(), List.of("SERVICE_REQUEST"), List.of("ＶＰＮ", "至急"), "UNASSIGNED");
        MvcTestResult created =
                post(rules, rule("至急の確認", "PRIORITY_CHANGED", conditions, internalComment("至急の依頼です")), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.conditions")
                .isEqualTo(Map.of(
                        "requestTypes", List.of(),
                        "priorities", List.of(),
                        "statuses", List.of(),
                        "workCategories", List.of("SERVICE_REQUEST"),
                        "labels", List.of("VPN", "至急"),
                        "assignee", "UNASSIGNED"));
        assertThat(get(rules, admin))
                .bodyJson()
                .extractingPath("$[0].conditions.assignee")
                .isEqualTo("UNASSIGNED");
        String key = submit(typeId);

        assertThat(put("/api/requests/" + key + "/priority", Map.of("priority", "HIGH"), agent))
                .hasStatusOk();
        assertThat(put("/api/requests/" + key + "/labels", Map.of("labels", List.of("至急")), agent))
                .hasStatusOk();
        assertThat(put("/api/requests/" + key + "/priority", Map.of("priority", "HIGHEST"), agent))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("auto.agent@example.com")),
                        agent))
                .hasStatusOk();
        assertThat(put("/api/requests/" + key + "/priority", Map.of("priority", "LOW"), agent))
                .hasStatusOk();

        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.body"))
                .containsExactly("至急の依頼です");
        assertThat(post(
                        rules,
                        rule(
                                "x",
                                "PRIORITY_CHANGED",
                                narrowed(List.of(), List.of(), List.of(), List.of(), List.of("空 白"), "ANY"),
                                comment("x")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rulesLabelRequestsAndHandThemToATeam() {
        String team = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/teams",
                        Map.of(
                                "name",
                                "一次対応",
                                "memberIds",
                                List.of(idOf("auto.agent@example.com")),
                                "assignment",
                                "ROUND_ROBIN",
                                "requestTypeIds",
                                List.of()),
                        admin),
                "$.id");
        assertThat(post(
                        rules,
                        rule(
                                "受付",
                                "REQUEST_CREATED",
                                conditions(),
                                Map.of("type", "ADD_LABEL", "label", "受付済み"),
                                Map.of("type", "ADD_LABEL", "label", "ＶＰＮ"),
                                Map.of("type", "HAND_OVER", "team", team)),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        rules,
                        rule("着手", "STATUS_CHANGED", conditions(), Map.of("type", "REMOVE_LABEL", "label", "受付済み")),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get(rules, admin), "$[0].actions[*].type"))
                .containsExactly("ADD_LABEL", "ADD_LABEL", "HAND_OVER");
        assertThat(read(get(rules, admin), "$[0].actions[1].label")).isEqualTo("VPN");

        String key = submit(typeId);

        assertThat(readAll(get("/api/requests/" + key, agent), "$.labels[*]")).containsExactly("VPN", "受付済み");
        assertThat(read(get("/api/requests/" + key, agent), "$.team.name")).isEqualTo("一次対応");
        assertThat(assigneeOf(key)).containsExactly("担当者");

        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();

        assertThat(readAll(get("/api/requests/" + key, agent), "$.labels[*]")).containsExactly("VPN");
    }

    @Test
    void labelAndTeamActionsNeedARealLabelAndATeamOfTheSupportDesk() {
        assertThat(post(
                        rules,
                        rule("x", "REQUEST_CREATED", conditions(), Map.of("type", "ADD_LABEL", "label", "空 白")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        rules,
                        rule(
                                "x",
                                "REQUEST_CREATED",
                                conditions(),
                                Map.of(
                                        "type",
                                        "HAND_OVER",
                                        "team",
                                        UUID.randomUUID().toString())),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(rules, admin), "$[*].id")).isEmpty();
    }

    @Test
    void rulesAssignOnlyAgentsWhoHandleTheSupportDesk() {
        signedIn("auto.outsider@example.com", "部外", "AGENT");
        handOnlyTo(supportDeskKey, List.of("auto.agent@example.com"), admin);

        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), assign("auto.outsider@example.com")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), assign("auto.agent@example.com")), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(rules, rule("y", "REQUEST_CREATED", conditions(), assign("auto.admin@example.com")), admin))
                .hasStatus(HttpStatus.CREATED);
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
                                moveTo(statusOf(supportDeskKey, "IN_PROGRESS")),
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
                        conditions(List.of(), List.of(), List.of(statusOf(supportDeskKey, "IN_PROGRESS"))),
                        moveTo(statusOf(supportDeskKey, "RESOLVED"))),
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
                                moveTo(statusOf(supportDeskKey, "CLOSED"))),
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
    void timedTriggersAndOnlyTheyNeedADelay() {
        Map<String, Object> idle = rule("放置", "REQUEST_IDLE", conditions(), comment("x"));
        assertThat(post(rules, idle, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        idle.put("waitMinutes", 0);
        assertThat(post(rules, idle, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        idle.put("waitMinutes", 30 * 24 * 60 + 1);
        assertThat(post(rules, idle, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        Map<String, Object> instant = rule("即時", "STATUS_CHANGED", conditions(), comment("x"));
        instant.put("waitMinutes", 60);
        assertThat(post(rules, instant, admin)).hasStatus(HttpStatus.BAD_REQUEST);

        idle.put("waitMinutes", 30 * 24 * 60);
        assertThat(post(rules, idle, admin))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.waitMinutes")
                .isEqualTo(30 * 24 * 60);
    }

    @Test
    void requestsLeftWaitingForTheCustomerAreResolvedOnce() {
        Map<String, Object> body = rule(
                "返信がなければ解決",
                "REQUEST_IDLE",
                conditions(List.of(), List.of(), List.of(statusOf(supportDeskKey, "WAITING_FOR_CUSTOMER"))),
                comment("ご返信がないため解決にしました"),
                moveTo(statusOf(supportDeskKey, "RESOLVED")));
        body.put("waitMinutes", 72 * 60);
        String ruleId = read(post(rules, body, admin), "$.id");
        String waiting = submit(typeId);
        String fresh = submit(typeId);
        String busy = submit(typeId);
        assertThat(transition(waiting, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();
        assertThat(transition(fresh, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();
        idleFor(waiting, 73);
        idleFor(busy, 73);
        idleFor(fresh, 71);

        clock.tick();
        clock.tick();

        assertThat(statusCategory(waiting)).isEqualTo("RESOLVED");
        assertThat(statusCategory(fresh)).isEqualTo("WAITING_FOR_CUSTOMER");
        assertThat(statusCategory(busy)).isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(readAll(get(rules + "/" + ruleId + "/runs", admin), "$[*].requestKey"))
                .containsExactly(waiting);
    }

    @Test
    void idleRulesActOncePerQuietSpell() {
        Map<String, Object> body = rule("放置の確認", "REQUEST_IDLE", conditions(), internalComment("放置されています"));
        body.put("waitMinutes", 60);
        String ruleId = read(post(rules, body, admin), "$.id");
        String key = submit(typeId);
        String closed = submit(typeId);
        assertThat(transition(closed, "RESOLVED", agent)).hasStatusOk();
        assertThat(transition(closed, "CLOSED", agent)).hasStatusOk();
        idleFor(key, 2);
        idleFor(closed, 2);

        clock.tick();
        idleFor(key, 2);
        clock.tick();

        assertThat(readAll(get(rules + "/" + ruleId + "/runs", admin), "$[*].requestKey"))
                .containsExactly(key);
        assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.body"))
                .containsExactly("放置されています");
    }

    @Test
    void requestsAboutToMissTheirSlaGetAnAssigneeOnce() {
        Map<String, Object> body =
                rule("SLA の期限が近い", "SLA_NEARLY_BREACHED", conditions(), assign("auto.agent@example.com"));
        body.put("waitMinutes", 60);
        String ruleId = read(post(rules, body, admin), "$.id");
        String late = submit(typeId);
        String early = submit(typeId);
        String resolved = submit(typeId);
        assertThat(transition(resolved, "RESOLVED", agent)).hasStatusOk();
        submittedDaysAgo(late, 7);
        submittedDaysAgo(resolved, 7);

        clock.tick();
        assertThat(put("/api/requests/" + late + "/assignee", Map.of(), agent)).hasStatusOk();
        clock.tick();

        assertThat(assigneeOf(late)).isEmpty();
        assertThat(assigneeOf(early)).isEmpty();
        assertThat(assigneeOf(resolved)).isEmpty();
        assertThat(readAll(get(rules + "/" + ruleId + "/runs", admin), "$[*].requestKey"))
                .containsExactly(late);
    }

    @Test
    void requestsAboutToMissAMetricOfTheSupportDeskAreDueToo() {
        assertThat(put(
                        "/api/support-desks/" + supportDeskKey + "/sla-metrics",
                        Map.of(
                                "metrics",
                                List.of(Map.of(
                                        "name",
                                        "作業の時間",
                                        "startsOn",
                                        "WORK_STARTED",
                                        "stopsOn",
                                        "RESOLVED",
                                        "pausedIn",
                                        List.of(),
                                        "goals",
                                        List.of(Map.of("priority", "MEDIUM", "targetMinutes", 30))))),
                        admin))
                .hasStatusOk();
        Map<String, Object> body =
                rule("作業の期限が近い", "SLA_NEARLY_BREACHED", conditions(), assign("auto.agent@example.com"));
        body.put("waitMinutes", 60);
        String ruleId = read(post(rules, body, admin), "$.id");
        String working = submit(typeId);
        String waiting = submit(typeId);
        assertThat(transition(working, "IN_PROGRESS", agent)).hasStatusOk();

        clock.tick();

        assertThat(readAll(get(rules + "/" + ruleId + "/runs", admin), "$[*].requestKey"))
                .containsExactly(working);
        assertThat(assigneeOf(working)).isNotEmpty();
        assertThat(assigneeOf(waiting)).isEmpty();
    }

    @Test
    void rulesMailTheReporterTheAssigneeAndOtherAddresses() {
        String team = supportDeskKey.toLowerCase(Locale.ROOT) + ".team@example.com";
        post(
                rules,
                rule(
                        "受付の連絡",
                        "REQUEST_CREATED",
                        conditions(),
                        notify("REPORTER", null, "受け付けました " + supportDeskKey, "担当者からご連絡します。"),
                        notify("ASSIGNEE", null, "担当になりました " + supportDeskKey, "対応してください。"),
                        notify("ADDRESS", team, "新しい依頼 " + supportDeskKey, "確認してください。")),
                admin);

        String key = submit(typeId);

        assertThat(mailpit.receivedBy("auto.alice@example.com"))
                .filteredOn(mail -> mail.subject().contains("受け付けました " + supportDeskKey))
                .singleElement()
                .satisfies(mail -> {
                    assertThat(mail.subject()).isEqualTo("[" + key + "] 受け付けました " + supportDeskKey);
                    assertThat(mail.text())
                            .startsWith("担当者からご連絡します。")
                            .contains(key + " PC が動かない")
                            .contains("/requests/" + key);
                });
        assertThat(mailpit.receivedBy(team))
                .singleElement()
                .satisfies(mail -> assertThat(mail.text()).contains("/queue/" + key));
        assertThat(mailpit.receivedBy("auto.agent@example.com"))
                .noneMatch(mail -> mail.subject().contains("担当になりました " + supportDeskKey));
    }

    @Test
    void mailsAndWebhooksNameWhereTheyGo() {
        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), notify("ADDRESS", null, "件名", "本文")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        rules,
                        rule("x", "REQUEST_CREATED", conditions(), notify("ADDRESS", "not-mail", "件名", "本文")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        rules,
                        rule("x", "REQUEST_CREATED", conditions(), notify("REPORTER", "a@example.com", "件名", "本文")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), notify("REPORTER", null, " ", "本文")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        for (String url : List.of("ftp://example.com/hook", "/hook", "https://", "https://exa mple.com")) {
            assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), webhook(url)), admin))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
        MvcTestResult created = post(
                rules,
                rule(
                        "x",
                        "REQUEST_CREATED",
                        conditions(),
                        notify("ADDRESS", " Team@Example.com ", "件名", "本文"),
                        webhook(" https://hooks.example.com/desk ")),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(read(created, "$.actions[0].address")).isEqualTo("team@example.com");
        assertThat(read(created, "$.actions[1].url")).isEqualTo("https://hooks.example.com/desk");
    }

    @Test
    void chatMessagesReachSlackAndTeamsInTheirOwnShape() throws IOException {
        Map<String, String> received = new java.util.concurrent.ConcurrentHashMap<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        for (String path : List.of("/slack", "/teams")) {
            server.createContext(path, exchange -> {
                received.put(path, new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
        }
        server.start();
        try {
            String base = "http://localhost:" + server.getAddress().getPort();
            MvcTestResult created = post(
                    rules,
                    rule(
                            "チャットに知らせる",
                            "REQUEST_CREATED",
                            conditions(),
                            chat("SLACK", base + "/slack", "新しい依頼です"),
                            chat("TEAMS", " " + base + "/teams ", "新しい依頼です")),
                    admin);
            assertThat(created).hasStatus(HttpStatus.CREATED);
            assertThat(read(created, "$.actions[1].url")).isEqualTo(base + "/teams");
            assertThat(read(created, "$.actions[1].service")).isEqualTo("TEAMS");

            String key = submit(typeId);

            assertThat(JsonPath.<String>read(received.get("/slack"), "$.blocks[0].text.text"))
                    .startsWith("新しい依頼です\n*<")
                    .contains("/queue/" + key + "|" + key + " ");
            assertThat(JsonPath.<String>read(received.get("/teams"), "$.attachments[0].content.type"))
                    .isEqualTo("AdaptiveCard");
            assertThat(JsonPath.<String>read(received.get("/teams"), "$.attachments[0].content.actions[0].url"))
                    .endsWith("/queue/" + key);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void aChatMessageNeedsAWebUrlAndText() {
        for (Map<String, Object> action : List.of(
                chat("SLACK", "ftp://example.com/hook", "本文"),
                chat("SLACK", "https://hooks.example.com/a", " "),
                chat("SLACK", "https://hooks.example.com/a", "x".repeat(2001)),
                Map.<String, Object>of(
                        "type", "CHAT", "service", "DISCORD", "url", "https://a.example", "message", "x"))) {
            assertThat(post(rules, rule("x", "REQUEST_CREATED", conditions(), action), admin))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
    }

    @Test
    void webhooksHearAboutTheRequestAndFailuresUndoTheRule() throws IOException {
        List<String> received = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/ok", exchange -> {
            received.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.createContext("/broken", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            String base = "http://localhost:" + server.getAddress().getPort();
            post(rules, rule("外部に知らせる", "STATUS_CHANGED", conditions(), webhook(base + "/ok")), admin);
            String brokenId = read(
                    post(
                            rules,
                            rule("壊れた連携", "STATUS_CHANGED", conditions(), comment("消える"), webhook(base + "/broken")),
                            admin),
                    "$.id");
            String key = submit(typeId);

            assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();

            assertThat(received).singleElement().satisfies(body -> {
                assertThat(JsonPath.<String>read(body, "$.rule")).isEqualTo("外部に知らせる");
                assertThat(JsonPath.<String>read(body, "$.trigger")).isEqualTo("STATUS_CHANGED");
                assertThat(JsonPath.<String>read(body, "$.request")).isEqualTo(key);
                assertThat(JsonPath.<String>read(body, "$.statusCategory")).isEqualTo("IN_PROGRESS");
                assertThat(JsonPath.<String>read(body, "$.link")).endsWith("/queue/" + key);
            });
            assertThat(readAll(get("/api/requests/" + key + "/activity", agent), "$[*].change.type"))
                    .containsExactly("STATUS_CHANGED");
            assertThat(readAll(get(rules + "/" + brokenId + "/runs", admin), "$[*].detail"))
                    .singleElement()
                    .asString()
                    .contains("answered 500");
        } finally {
            server.stop(0);
        }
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

    private void idleFor(String key, int hours) {
        jdbc.sql("UPDATE service_requests SET updated_at = now() - make_interval(hours => :hours)"
                        + " WHERE id = (SELECT r.id FROM service_requests r JOIN support_desks p ON p.id = r.support_desk_id"
                        + " WHERE p.key || '-' || r.number = :key)")
                .param("hours", hours)
                .param("key", key)
                .update();
    }

    private void submittedDaysAgo(String key, int days) {
        jdbc.sql("UPDATE service_requests SET created_at = now() - make_interval(days => :days)"
                        + " WHERE id = (SELECT r.id FROM service_requests r JOIN support_desks p ON p.id = r.support_desk_id"
                        + " WHERE p.key || '-' || r.number = :key)")
                .param("days", days)
                .param("key", key)
                .update();
    }

    private String requestType(String name) {
        MvcTestResult type = post(
                "/api/support-desks/" + supportDeskKey + "/request-types",
                Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        return read(type, "$.id");
    }

    private String submit(String requestTypeId) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", requestTypeId, "summary", "PC が動かない", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String statusOf(String supportDesk, String category) {
        return readAll(
                        get("/api/support-desks/" + supportDesk + "/workflow", admin),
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

    private static Map<String, Object> notify(String recipient, @Nullable String address, String subject, String body) {
        Map<String, Object> action = new HashMap<>();
        action.put("type", "NOTIFY");
        action.put("recipient", recipient);
        action.put("address", address);
        action.put("subject", subject);
        action.put("body", body);
        return action;
    }

    private static Map<String, Object> chat(String service, String url, String message) {
        return Map.of("type", "CHAT", "service", service, "url", url, "message", message);
    }

    private static Map<String, Object> webhook(String url) {
        return Map.of("type", "WEBHOOK", "url", url);
    }

    private static Map<String, Object> internalComment(String body) {
        return Map.of("type", "COMMENT", "body", body, "internal", true);
    }

    private static Map<String, Object> comment(String body) {
        return Map.of("type", "COMMENT", "body", body, "internal", false);
    }

    private static Map<String, Object> conditions() {
        return conditions(List.of(), List.of(), List.of());
    }

    private static Map<String, Object> conditions(
            List<String> requestTypes, List<String> priorities, List<String> statuses) {
        return narrowed(requestTypes, priorities, statuses, List.of(), List.of(), "ANY");
    }

    private static Map<String, Object> narrowed(
            List<String> requestTypes,
            List<String> priorities,
            List<String> statuses,
            List<String> workCategories,
            List<String> labels,
            String assignee) {
        return Map.of(
                "requestTypes",
                requestTypes,
                "priorities",
                priorities,
                "statuses",
                statuses,
                "workCategories",
                workCategories,
                "labels",
                labels,
                "assignee",
                assignee);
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
