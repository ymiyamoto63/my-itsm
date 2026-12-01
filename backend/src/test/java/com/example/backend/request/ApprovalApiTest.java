package com.example.backend.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ApprovalApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor reporter;
    private RequestPostProcessor manager;
    private RequestPostProcessor stranger;
    private String managerEmail = "";
    private String agentEmail = "";
    private String projectKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        managerEmail = "approval" + run + ".manager@example.com";
        agentEmail = "approval" + run + ".agent@example.com";
        admin = signedIn("approval.admin@example.com", "管理者", "ADMIN");
        agent = signedIn(agentEmail, "担当者", "AGENT");
        reporter = signedIn("approval.reporter@example.com", "アリス", "CUSTOMER");
        manager = signedIn(managerEmail, "部長", "CUSTOMER");
        stranger = signedIn("approval.stranger@example.com", "ボブ", "CUSTOMER");
        projectKey = "AP" + run;
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "承認", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
                        Map.of("name", "購入", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        askForApprovalOnArrival(projectKey, List.of(managerEmail, agentEmail), admin);
    }

    @Test
    void anApproverLetsTheRequestThrough() {
        MvcTestResult submitted = submit();
        String key = read(submitted, "$.key");
        assertThat(readAll(submitted, "$.approval.approvers[*].displayName")).containsExactlyInAnyOrder("部長", "担当者");
        assertThat(submitted).bodyJson().extractingPath("$.approval.awaitsYou").isEqualTo(false);
        assertThat(mailpit.receivedBy(managerEmail))
                .extracting(ReceivedMail::subject)
                .containsExactly("[" + key + "] 承認をお願いします: モニターを買いたい");

        assertThat(readAll(get("/api/approvals", manager), "$[*].key")).containsExactly(key);
        assertThat(get("/api/requests/" + key, manager))
                .bodyJson()
                .extractingPath("$.approval.awaitsYou")
                .isEqualTo(true);

        MvcTestResult approved = decide(key, "APPROVED", manager);

        assertThat(approved).hasStatusOk();
        assertThat(approved).bodyJson().extractingPath("$.status.name").isEqualTo("対応中");
        assertThat(approved).bodyJson().extractingPath("$.approval").isNull();
        assertThat(readAll(get("/api/approvals", manager), "$[*].key")).isEmpty();
        MvcTestResult activity = get("/api/requests/" + key + "/activity", reporter);
        assertThat(readAll(activity, "$[*].change.type")).containsExactly("APPROVAL_DECIDED", "STATUS_CHANGED");
        assertThat(read(activity, "$[0].change.decision")).isEqualTo("APPROVED");
        assertThat(read(activity, "$[0].actor.displayName")).isEqualTo("部長");
    }

    @Test
    void aDeclinedRequestMovesToTheDeclinedStatus() {
        String key = read(submit(), "$.key");

        MvcTestResult declined = decide(key, "DECLINED", agent);

        assertThat(declined).bodyJson().extractingPath("$.status.name").isEqualTo("解決済み");
        assertThat(get("/api/requests/" + key + "/activity", agent))
                .bodyJson()
                .extractingPath("$[0].change.decision")
                .isEqualTo("DECLINED");
    }

    @Test
    void aCustomerApproverCanAskTheReporterBeforeDeciding() {
        String key = read(submit(), "$.key");
        assertThat(readAll(get("/api/requests/" + key, manager), "$.reporterActions[*]"))
                .containsExactly("REPLY");

        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "どの機種ですか"), manager))
                .hasStatus(HttpStatus.CREATED);

        assertThat(readAll(get("/api/requests/" + key, agent), "$.reporterActions[*]"))
                .isEmpty();
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.body"))
                .containsExactly("どの機種ですか");
    }

    @Test
    void onlyApproversDecide() {
        String key = read(submit(), "$.key");

        assertThat(decide(key, "APPROVED", stranger)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key, stranger)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(decide(key, "APPROVED", reporter)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(decide(key, "APPROVED", admin)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get("/api/approvals", stranger), "$[*].key")).isEmpty();
    }

    @Test
    void theFirstDecisionSettlesTheApproval() {
        String key = read(submit(), "$.key");
        assertThat(decide(key, "APPROVED", manager)).hasStatusOk();

        assertThat(decide(key, "DECLINED", agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(decide(key, "DECLINED", manager)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aBoardNeedsEnoughApprovalsAndAnyDeclineStopsTheRequest() {
        assertThat(askForApprovalOnArrival(projectKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 3, admin))
                .isEqualTo(400);
        assertThat(askForApprovalOnArrival(projectKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
        assertThat(get("/api/projects/" + projectKey + "/workflow", admin))
                .bodyJson()
                .extractingPath("$.statuses[0].approval.needed")
                .isEqualTo(2);
        String key = read(submit(), "$.key");

        MvcTestResult first = decide(key, "APPROVED", manager);

        assertThat(first)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status.name")
                .isEqualTo("サポート待ち");
        assertThat(readAll(first, "$.approval.approvedBy[*].displayName")).containsExactly("部長");
        assertThat(first).bodyJson().extractingPath("$.approval.needed").isEqualTo(2);
        assertThat(first).bodyJson().extractingPath("$.approval.awaitsYou").isEqualTo(false);
        assertThat(readAll(get("/api/approvals", manager), "$[*].key")).isEmpty();
        assertThat(readAll(get("/api/approvals", agent), "$[*].key")).contains(key);
        assertThat(decide(key, "APPROVED", manager)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + key, manager)).hasStatusOk();

        MvcTestResult second = decide(key, "APPROVED", agent);

        assertThat(second)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status.name")
                .isEqualTo("対応中");
        assertThat(second).bodyJson().extractingPath("$.approval").isNull();
        assertThat(readAll(get("/api/requests/" + key + "/activity", reporter), "$[*].change.type"))
                .containsExactly("APPROVAL_DECIDED", "APPROVAL_DECIDED", "STATUS_CHANGED");

        String declined = read(submit(), "$.key");
        assertThat(decide(declined, "APPROVED", manager)).hasStatusOk();
        assertThat(decide(declined, "DECLINED", agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status.category")
                .isEqualTo("RESOLVED");
    }

    @Test
    void movingARequestAwayWithdrawsTheApprovalAndMovingItBackAsksAgain() {
        String key = read(submit(), "$.key");

        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();
        assertThat(readAll(get("/api/approvals", manager), "$[*].key")).isEmpty();
        assertThat(get("/api/requests/" + key, agent))
                .bodyJson()
                .extractingPath("$.approval")
                .isNull();

        assertThat(transition(key, "WAITING_FOR_SUPPORT", agent)).hasStatusOk();
        assertThat(readAll(get("/api/approvals", manager), "$[*].key")).containsExactly(key);
        assertThat(mailpit.receivedBy(managerEmail)).hasSize(2);
    }

    @Test
    void anApprovalKeepsTheStepItStartedWith() {
        String key = read(submit(), "$.key");
        String uri = "/api/projects/" + projectKey + "/workflow";
        MvcTestResult workflow = get(uri, admin);
        List<Map<String, Object>> statuses = JsonPath.read(body(workflow), "$.statuses");
        statuses.getFirst().put("approval", null);
        assertThat(put(uri, Map.of("statuses", statuses, "initial", 0, "transitions", List.of()), admin))
                .hasStatusOk();

        MvcTestResult approved = decide(key, "APPROVED", manager);

        assertThat(approved).bodyJson().extractingPath("$.status.name").isEqualTo("対応中");
    }

    @Test
    void theWorkflowShowsWhoApprovesAndWhereRequestsGo() {
        MvcTestResult workflow = get("/api/projects/" + projectKey + "/workflow", admin);

        assertThat(readAll(workflow, "$.statuses[0].approval.approvers[*].email"))
                .containsExactlyInAnyOrder(managerEmail, agentEmail);
        assertThat(readAll(workflow, "$.statuses[0].approval.approvers[*].displayName"))
                .containsExactlyInAnyOrder("部長", "担当者");
        assertThat(workflow)
                .bodyJson()
                .extractingPath("$.statuses[0].approval.approved")
                .isEqualTo(1);
        assertThat(workflow)
                .bodyJson()
                .extractingPath("$.statuses[0].approval.declined")
                .isEqualTo(3);
        assertThat(workflow).bodyJson().extractingPath("$.statuses[1].approval").isNull();
    }

    @Test
    void approversNeedAnAccount() {
        String uri = "/api/projects/" + projectKey + "/workflow";
        Map<String, Object> unknown = Map.of(
                "statuses",
                List.of(
                        Map.of(
                                "name",
                                "受付",
                                "category",
                                "WAITING_FOR_SUPPORT",
                                "approval",
                                Map.of(
                                        "approvers",
                                        List.of(Map.of("email", "nobody@example.com")),
                                        "approved",
                                        1,
                                        "declined",
                                        1,
                                        "scope",
                                        "EVERY_REQUEST")),
                        Map.of("name", "解決", "category", "RESOLVED")),
                "initial",
                0,
                "transitions",
                List.of());
        assertThat(put(uri, unknown, admin)).hasStatus(HttpStatus.BAD_REQUEST);

        Map<String, Object> malformed = Map.of(
                "statuses",
                List.of(
                        Map.of(
                                "name",
                                "受付",
                                "category",
                                "WAITING_FOR_SUPPORT",
                                "approval",
                                Map.of(
                                        "approvers",
                                        List.of(Map.of("email", "not an address")),
                                        "approved",
                                        1,
                                        "declined",
                                        1,
                                        "scope",
                                        "EVERY_REQUEST")),
                        Map.of("name", "解決", "category", "RESOLVED")),
                "initial",
                0,
                "transitions",
                List.of());
        assertThat(put(uri, malformed, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(uri, admin), "$.statuses[*].name")).hasSize(5);
    }

    private MvcTestResult submit() {
        MvcTestResult created = post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "モニターを買いたい", "details", "", "answers", Map.of()),
                reporter);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return created;
    }

    private MvcTestResult decide(String key, String decision, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/approval", Map.of("decision", decision), as);
    }
}
