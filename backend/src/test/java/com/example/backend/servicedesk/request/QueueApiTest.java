package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class QueueApiTest extends ApiTest {

    private static final String OPEN = "status=WAITING_FOR_SUPPORT&status=IN_PROGRESS&status=WAITING_FOR_CUSTOMER";
    private static final String MINE = OPEN + "&assignee=me";
    private static final String UNASSIGNED = OPEN + "&assignee=none";
    private static final String DONE = "status=RESOLVED&status=CLOSED";

    private static final AtomicInteger KEYS = new AtomicInteger();

    @Autowired
    ServiceRequests requests;

    @Autowired
    ItServiceWorkflows workflows;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private String agentId = "";
    private String adminId = "";
    private String aliceId = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("queue.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("queue.agent@example.com", "担当者", "AGENT");
        alice = signedIn("queue.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("queue.bob@example.com", "ボブ", "CUSTOMER");
        adminId = idOf("queue.admin@example.com");
        agentId = idOf("queue.agent@example.com");
        aliceId = idOf("queue.alice@example.com");

        itServiceKey = "Q" + KEYS.incrementAndGet() + "Q";
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "キュー", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        typeId = read(type, "$.id");
    }

    @Test
    @Requirement(id = "R69-0-1")
    void newRequestsWaitUnassignedAtMediumPriority() {
        MvcTestResult created = submit("PC が動かない");

        assertThat(created).bodyJson().extractingPath("$.priority").isEqualTo("MEDIUM");
        assertThat(created).bodyJson().extractingPath("$.assignee").isNull();
        assertThat(created).bodyJson().extractingPath("$.reporter.displayName").isEqualTo("アリス");
        assertThat(created).bodyJson().extractingPath("$.reporter.id").isEqualTo(aliceId);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.nextStatuses[*].category")
                .asArray()
                .containsExactly("IN_PROGRESS", "WAITING_FOR_CUSTOMER", "RESOLVED");
        assertThat(created).bodyJson().extractingPath("$.updatedAt").isEqualTo(read(created, "$.createdAt"));
        assertThat(queue(UNASSIGNED, agent)).contains(read(created, "$.key"));
    }

    @Test
    @Requirement(id = "R69-0-11", value = "スタッフは、ワークフローで今のステータスから移れるステータスにだけ依頼を移せ、移すたびに誰が変えたかが履歴に残る")
    void agentMovesARequestThroughTheWorkflow() {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(transition(key, "IN_PROGRESS", agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status.category")
                .isEqualTo("IN_PROGRESS");
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(queue(DONE, agent)).contains(key);
        assertThat(queue(OPEN, agent)).doesNotContain(key);
        assertThat(transition(key, "CLOSED", admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.nextStatuses[*].category")
                .asArray()
                .isEmpty();

        assertThat(activityTypes(key, agent)).containsExactly("STATUS_CHANGED", "STATUS_CHANGED", "STATUS_CHANGED");
        assertThat(activity(key, agent))
                .bodyJson()
                .extractingPath("$[0].change")
                .isEqualTo(Map.of(
                        "type",
                        "STATUS_CHANGED",
                        "from",
                        Map.of("name", "サポート待ち", "category", "WAITING_FOR_SUPPORT"),
                        "to",
                        Map.of("name", "対応中", "category", "IN_PROGRESS")));
        assertThat(activity(key, agent))
                .bodyJson()
                .extractingPath("$[2].actor.id")
                .isEqualTo(adminId);
    }

    @Test
    @Requirement(id = "R69-0-11")
    void transitionsOutsideTheWorkflowAreRejected() {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(transition(key, "CLOSED", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(transition(key, "WAITING_FOR_SUPPORT", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(activityTypes(key, agent)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-6", value = "お客様はキューを開けず、依頼のステータス・担当者・優先度を変えることも社内メモを書くこともできない")
    void customersCannotHandleRequests() {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(transition(key, "RESOLVED", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(update(key, "assignee", assignee(aliceId), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(update(key, "priority", Map.of("priority", "HIGH"), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(comment(key, "社内メモ", true, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/queue?" + OPEN).with(alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/staff").with(alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-15", value = "スタッフは依頼の担当者をエージェントか管理者から選び、優先度を最高・高・中・低・最低から選んで変えられ、変えるたびに履歴に残る")
    void agentsAssignRequestsToStaffOnly() {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(update(key, "assignee", assignee(aliceId), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(update(key, "assignee", assignee(UUID.randomUUID().toString()), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(update(key, "assignee", assignee(agentId), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.assignee.displayName")
                .isEqualTo("担当者");
        assertThat(queue(MINE, agent)).contains(key);
        assertThat(queue(MINE, admin)).doesNotContain(key);
        assertThat(queue(UNASSIGNED, agent)).doesNotContain(key);

        assertThat(update(key, "assignee", assignee(agentId), agent)).hasStatusOk();
        assertThat(update(key, "assignee", assignee(adminId), agent)).hasStatusOk();
        assertThat(update(key, "assignee", assignee(null), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.assignee")
                .isNull();

        MvcTestResult history = activity(key, agent);
        assertThat(activityTypes(key, agent))
                .containsExactly("ASSIGNEE_CHANGED", "ASSIGNEE_CHANGED", "ASSIGNEE_CHANGED");
        assertThat(history).bodyJson().extractingPath("$[0].change.from").isNull();
        assertThat(history)
                .bodyJson()
                .extractingPath("$[0].change.to.displayName")
                .isEqualTo("担当者");
        assertThat(history).bodyJson().extractingPath("$[1].change.from.id").isEqualTo(agentId);
        assertThat(history)
                .bodyJson()
                .extractingPath("$[1].change.to.displayName")
                .isEqualTo("管理者");
        assertThat(history).bodyJson().extractingPath("$[2].change.to").isNull();
    }

    @Test
    @Requirement(id = "R69-0-390", value = "依頼の担当者にできるのは、管理者と、そのサービスを扱うエージェントだけ")
    void onlyAdminsAndAgentsWhoHandleTheServiceAreAssigned() {
        String key = read(submit("PC が動かない"), "$.key");
        signedIn("queue.outsider@example.com", "別の担当者", "AGENT");
        String outsiderId = idOf("queue.outsider@example.com");
        handOnlyTo(itServiceKey, List.of("queue.agent@example.com"), admin);

        assertThat(update(key, "assignee", assignee(outsiderId), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(update(key, "assignee", assignee(outsiderId), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(update(key, "assignee", assignee(aliceId), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(read(update(key, "assignee", assignee(agentId), admin), "$.assignee.id"))
                .isEqualTo(agentId);
        assertThat(read(update(key, "assignee", assignee(adminId), agent), "$.assignee.id"))
                .isEqualTo(adminId);
        assertThat(activityTypes(key, admin)).containsExactly("ASSIGNEE_CHANGED", "ASSIGNEE_CHANGED");
    }

    @Test
    void finishedRequestsLeaveTheAssigneesQueue() {
        String key = read(submit("PC が動かない"), "$.key");
        assertThat(update(key, "assignee", assignee(agentId), agent)).hasStatusOk();

        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();

        assertThat(queue(MINE, agent)).doesNotContain(key);
        assertThat(queue(DONE, agent)).contains(key);
    }

    @Test
    @Requirement(id = "R69-0-15")
    void agentsChangePriority() {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(update(key, "priority", Map.of("priority", "HIGHEST"), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.priority")
                .isEqualTo("HIGHEST");
        assertThat(update(key, "priority", Map.of("priority", "HIGHEST"), agent))
                .hasStatusOk();
        assertThat(update(key, "priority", Map.of("priority", "URGENT"), agent)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(activity(key, agent))
                .bodyJson()
                .extractingPath("$[*].change")
                .isEqualTo(List.of(Map.of("type", "PRIORITY_CHANGED", "from", "MEDIUM", "to", "HIGHEST")));
    }

    @Test
    @Requirement(id = "R69-0-18", value = "スタッフの公開の返信はお客様に見えるが、社内メモと、担当者や優先度の変更はお客様に見えない")
    void customersSeeRepliesButNotInternalNotes() {
        String key = read(submit("PC が動かない"), "$.key");
        assertThat(update(key, "assignee", assignee(agentId), agent)).hasStatusOk();
        assertThat(update(key, "priority", Map.of("priority", "HIGH"), agent)).hasStatusOk();

        MvcTestResult reply = comment(key, " 再起動してください ", false, agent);
        assertThat(reply).hasStatus(HttpStatus.CREATED);
        assertThat(reply)
                .bodyJson()
                .extractingPath("$.change")
                .asMap()
                .containsEntry("editedAt", null)
                .containsAllEntriesOf(Map.of(
                        "deleted",
                        false,
                        "type",
                        "COMMENTED",
                        "body",
                        "再起動してください",
                        "internal",
                        false,
                        "attachments",
                        List.of(),
                        "mentioned",
                        List.of()));
        assertThat(reply).bodyJson().extractingPath("$.actor.displayName").isEqualTo("担当者");
        assertThat(comment(key, "ハードウェア故障かも", true, agent)).hasStatus(HttpStatus.CREATED);
        assertThat(transition(key, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();

        assertThat(activityTypes(key, agent))
                .containsExactly("ASSIGNEE_CHANGED", "PRIORITY_CHANGED", "COMMENTED", "COMMENTED", "STATUS_CHANGED");
        assertThat(activityTypes(key, alice)).containsExactly("COMMENTED", "STATUS_CHANGED");
        assertThat(activity(key, alice))
                .bodyJson()
                .extractingPath("$[0].change.body")
                .isEqualTo("再起動してください");
    }

    @Test
    @Requirement(id = "R69-0-19", value = "コメントの本文は 10000 文字までで、ファイルを付けないときは空にできない")
    void commentsNeedABody() {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(comment(key, "  ", false, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(comment(key, "あ".repeat(10_001), false, agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-5", value = "キューと自分の依頼は、既定で最後に動きのあった依頼から並び、コメントや返信のあった依頼は先頭に上がる")
    void handlingARequestMovesItToTheTopOfTheQueue() {
        String older = read(submit("古い依頼"), "$.key");
        String newer = read(submit("新しい依頼"), "$.key");
        assertThat(queue(OPEN, agent)).containsSubsequence(newer, older);

        assertThat(comment(older, "確認中です", false, agent)).hasStatus(HttpStatus.CREATED);

        assertThat(queue(OPEN, agent)).containsSubsequence(older, newer);
        assertThat(myRequests()).containsSubsequence(older, newer);
    }

    @Test
    void othersCannotSeeTheActivityOfARequest() {
        String key = read(submit("PC が動かない"), "$.key");
        RequestPostProcessor bob = signedIn("queue.bob@example.com", "ボブ", "CUSTOMER");

        assertThat(activity(key, bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(comment(itServiceKey + "-999", "x", false, agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-12")
    void statusChangeAppliesOnlyFromTheStatusTheChangeWasBasedOn() {
        RequestKey key = RequestKey.parse(read(submit("PC が動かない"), "$.key"));
        RequestId id = requests.findByKey(key).orElseThrow().id();

        Workflow workflow = workflows.find(key.itService());
        StatusId waiting = workflow.initial();
        StatusId inProgress = statusIn(workflow, StatusCategory.IN_PROGRESS);
        StatusId resolved = statusIn(workflow, StatusCategory.RESOLVED);

        assertThat(requests.changeStatus(id, inProgress, resolved)).isFalse();
        assertThat(requests.changeStatus(id, waiting, resolved)).isTrue();
        assertThat(requests.findByKey(key).orElseThrow().status().id()).isEqualTo(resolved);
    }

    @Test
    void unknownFilterValuesAreRejected() {
        assertThat(mvc.get().uri("/api/queue?status=ALL").with(agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/queue?assignee=someone").with(agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/queue?sla=LATE").with(agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void staffListHasAgentsAndAdminsOnly() {
        MvcTestResult staff = mvc.get().uri("/api/staff").with(agent).exchange();
        List<String> ids = readAll(staff, "$[*].id");

        assertThat(ids).contains(agentId, adminId).doesNotContain(aliceId);
    }

    @Test
    @Requirement(id = "R69-0-14", value = "お客様の返信待ちの依頼にお客様が返信するとサポート待ちに戻り、ほかのステータスではお客様が返信してもステータスは変わらない")
    void customerReplyBringsARequestWaitingForThemBackToSupport() {
        String key = read(submit("PC が動かない"), "$.key");
        assertThat(transition(key, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();

        assertThat(reply(key, " 再起動しても直りません ", alice))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.change")
                .asMap()
                .containsEntry("editedAt", null)
                .containsAllEntriesOf(Map.of(
                        "deleted",
                        false,
                        "type",
                        "COMMENTED",
                        "body",
                        "再起動しても直りません",
                        "internal",
                        false,
                        "attachments",
                        List.of(),
                        "mentioned",
                        List.of()));

        assertThat(mvc.get().uri("/api/requests/" + key).with(agent))
                .bodyJson()
                .extractingPath("$.status.category")
                .isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(activityTypes(key, agent)).containsExactly("STATUS_CHANGED", "COMMENTED", "STATUS_CHANGED");
        assertThat(activity(key, agent))
                .bodyJson()
                .extractingPath("$[2]")
                .isEqualTo(Map.of(
                        "actor",
                        Map.of("type", "PERSON", "id", aliceId, "displayName", "アリス"),
                        "at",
                        read(activity(key, agent), "$[2].at"),
                        "change",
                        Map.of(
                                "type",
                                "STATUS_CHANGED",
                                "from",
                                Map.of("name", "お客様の返信待ち", "category", "WAITING_FOR_CUSTOMER"),
                                "to",
                                Map.of("name", "サポート待ち", "category", "WAITING_FOR_SUPPORT"))));
    }

    @Test
    @Requirement(id = "R69-0-14")
    void customerReplyKeepsTheStatusOtherwise() {
        String key = read(submit("PC が動かない"), "$.key");
        String other = read(submit("別の依頼"), "$.key");
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();
        assertThat(transition(other, "IN_PROGRESS", agent)).hasStatusOk();

        assertThat(reply(key, "補足です", alice)).hasStatus(HttpStatus.CREATED);

        assertThat(mvc.get().uri("/api/requests/" + key).with(alice))
                .bodyJson()
                .extractingPath("$.status.category")
                .isEqualTo("IN_PROGRESS");
        assertThat(activityTypes(key, alice)).containsExactly("STATUS_CHANGED", "COMMENTED");
        assertThat(queue(OPEN, agent).indexOf(key))
                .isLessThan(queue(OPEN, agent).indexOf(other));
    }

    @Test
    @Requirement(id = "R69-0-13", value = "依頼の解決と再オープンは報告者だけができ、完了した依頼には返信も再オープンもできない")
    void customerResolvesAndReopensTheirRequest() {
        MvcTestResult created = submit("PC が動かない");
        String key = read(created, "$.key");
        assertThat(created)
                .bodyJson()
                .extractingPath("$.reporterActions")
                .asArray()
                .containsExactly("REPLY", "RESOLVE");

        assertThat(post("/api/requests/" + key + "/resolve", Map.of(), alice))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.reporterActions")
                .asArray()
                .containsExactly("REPLY", "REOPEN");
        assertThat(post("/api/requests/" + key + "/resolve", Map.of(), alice)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(post("/api/requests/" + key + "/reopen", Map.of(), alice))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status.category")
                .isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(post("/api/requests/" + key + "/reopen", Map.of(), alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(activityTypes(key, alice)).containsExactly("STATUS_CHANGED", "STATUS_CHANGED");
    }

    @Test
    @Requirement(id = "R69-0-13")
    void closedRequestsTakeNoMoreReplies() {
        String key = read(submit("PC が動かない"), "$.key");
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(reply(key, "まだ直っていません", alice)).hasStatus(HttpStatus.CREATED);
        assertThat(transition(key, "CLOSED", agent)).hasStatusOk();

        assertThat(mvc.get().uri("/api/requests/" + key).with(alice))
                .bodyJson()
                .extractingPath("$.reporterActions")
                .asArray()
                .isEmpty();
        assertThat(reply(key, "もう一度", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/requests/" + key + "/reopen", Map.of(), alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-13")
    void onlyTheReporterRepliesResolvesAndReopens() {
        String key = read(submit("PC が動かない"), "$.key");

        assertThat(mvc.get().uri("/api/requests/" + key).with(agent))
                .bodyJson()
                .extractingPath("$.reporterActions")
                .asArray()
                .isEmpty();
        assertThat(reply(key, "代わりに返信", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/requests/" + key + "/resolve", Map.of(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(reply(key, "のぞき見", bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/requests/" + key + "/resolve", Map.of(), bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(reply(key, "  ", alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(activityTypes(key, agent)).isEmpty();
    }

    private static StatusId statusIn(Workflow workflow, StatusCategory category) {
        return workflow.statuses().stream()
                .filter(status -> status.category() == category)
                .findFirst()
                .orElseThrow()
                .id();
    }

    private MvcTestResult submit(String summary) {
        return post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
    }

    private MvcTestResult comment(String key, String body, boolean internal, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/comments", Map.of("body", body, "internal", internal), as);
    }

    private MvcTestResult reply(String key, String body, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/replies", Map.of("body", body), as);
    }

    private static Map<String, @Nullable Object> assignee(@Nullable String id) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("assigneeId", id);
        return body;
    }

    private MvcTestResult activity(String key, RequestPostProcessor as) {
        return mvc.get().uri("/api/requests/" + key + "/activity").with(as).exchange();
    }

    private List<String> activityTypes(String key, RequestPostProcessor as) {
        return readAll(activity(key, as), "$[*].change.type");
    }

    private List<String> queue(String query, RequestPostProcessor as) {
        MvcTestResult result = mvc.get().uri("/api/queue?" + query).with(as).exchange();
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].key");
    }

    private List<String> myRequests() {
        MvcTestResult result = mvc.get().uri("/api/requests/mine").with(alice).exchange();
        return readAll(result, "$[*].key");
    }

    private MvcTestResult update(String key, String property, Object body, RequestPostProcessor as) {
        return put("/api/requests/" + key + "/" + property, body, as);
    }
}
