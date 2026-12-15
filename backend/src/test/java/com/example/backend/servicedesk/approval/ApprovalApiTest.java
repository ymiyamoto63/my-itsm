package com.example.backend.servicedesk.approval;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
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
    private String itServiceKey = "";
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
        inOneCompany("approval.reporter@example.com", managerEmail);
        itServiceKey = "AP" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "承認", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "購入", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), admin);
    }

    @Test
    @Requirement(id = "R69-0-30")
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
    @Requirement(id = "R69-0-30")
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
    @Requirement(id = "R69-0-33", value = "お客様の承認者は、決める前に依頼に返信して報告者に尋ねられる")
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
    @Requirement(id = "R69-0-32", value = "承認・却下できるのはまだ決めていない承認者だけで、スタッフの承認者はサービスの主管部の責任者か社員である間だけ決められる")
    void onlyApproversDecide() {
        String key = read(submit(), "$.key");

        assertThat(decide(key, "APPROVED", stranger)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key, stranger)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(decide(key, "APPROVED", reporter)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(decide(key, "APPROVED", admin)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get("/api/approvals", stranger), "$[*].key")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-32")
    void theFirstDecisionSettlesTheApproval() {
        String key = read(submit(), "$.key");
        assertThat(decide(key, "APPROVED", manager)).hasStatusOk();

        assertThat(decide(key, "DECLINED", agent)).hasStatus(HttpStatus.CONFLICT);
        assertThat(decide(key, "DECLINED", manager)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-30", value = "承認が必要な数に達すると依頼は承認後のステータスへ、承認者の誰か 1 人が却下すると却下後のステータスへ進み、決定は履歴に残る")
    void aBoardNeedsEnoughApprovalsAndAnyDeclineStopsTheRequest() {
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 3, admin))
                .isEqualTo(400);
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
        assertThat(get("/api/services/" + itServiceKey + "/workflow", admin))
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
    @Requirement(id = "R69-0-30")
    void approversDecidingAtOnceStillLetTheRequestThrough() {
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
        for (int attempt = 0; attempt < 10; attempt++) {
            String key = read(submit(), "$.key");

            atOnce(() -> decide(key, "APPROVED", manager), () -> decide(key, "APPROVED", agent));

            assertThat(get("/api/requests/" + key, agent))
                    .bodyJson()
                    .extractingPath("$.status.name")
                    .isEqualTo("対応中");
        }
    }

    @Test
    void removingApproversAtOnceKeepsEnoughToApprove() {
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
        String extraEmail = "approval" + RUNS.get() + ".third@example.com";
        signedIn(extraEmail, "係長", "CUSTOMER");
        inOneCompany("approval.reporter@example.com", extraEmail);
        for (int attempt = 0; attempt < 10; attempt++) {
            String key = read(submit(), "$.key");
            assertThat(addApprover(key, extraEmail, agent)).hasStatusOk();
            List<String> ids = readAll(get("/api/requests/" + key, agent), "$.approval.approvers[*].id");
            String uri = "/api/requests/" + key + "/approval/approvers/";

            atOnce(() -> delete(uri + ids.get(0), agent), () -> delete(uri + ids.get(1), agent));

            assertThat(readAll(get("/api/requests/" + key, agent), "$.approval.approvers[*].id"))
                    .hasSize(2);
        }
    }

    @Test
    @Requirement(id = "R69-0-372")
    void addingTheSameApproverAtOnceAddsThemOnce() {
        String extraEmail = "approval" + RUNS.get() + ".twice@example.com";
        signedIn(extraEmail, "係長", "CUSTOMER");
        inOneCompany("approval.reporter@example.com", extraEmail);
        for (int attempt = 0; attempt < 10; attempt++) {
            String key = read(submit(), "$.key");

            List<Integer> statuses =
                    atOnce(() -> addApprover(key, extraEmail, agent), () -> addApprover(key, extraEmail, agent));

            assertThat(statuses).containsExactlyInAnyOrder(200, 400);
        }
    }

    @Test
    @Requirement(id = "R69-0-372", value = "スタッフは依頼ごとに承認者を足し外しでき、足した承認者には承認の依頼が届き、お客様は足し外しできない")
    void agentsAddAndRemoveApproversOfOneRequest() {
        String key = read(submit(), "$.key");
        String extraEmail = "approval" + RUNS.get() + ".extra@example.com";
        RequestPostProcessor extra = signedIn(extraEmail, "課長", "CUSTOMER");
        inOneCompany("approval.reporter@example.com", extraEmail);

        MvcTestResult added = addApprover(key, extraEmail, agent);

        assertThat(readAll(added, "$.approvers[*].displayName")).containsExactlyInAnyOrder("部長", "担当者", "課長");
        assertThat(mailpit.receivedBy(extraEmail))
                .extracting(ReceivedMail::subject)
                .containsExactly("[" + key + "] 承認をお願いします: モニターを買いたい");
        assertThat(readAll(get("/api/approvals", extra), "$[*].key")).containsExactly(key);
        assertThat(addApprover(key, extraEmail, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(addApprover(key, "nobody" + RUNS.get() + "@example.com", agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(addApprover(key, extraEmail, reporter)).hasStatus(HttpStatus.FORBIDDEN);

        String extraId = readAll(
                        get("/api/requests/" + key, extra), "$.approval.approvers[?(@.displayName == '課長')].id")
                .getFirst();
        assertThat(delete("/api/requests/" + key + "/approval/approvers/" + extraId, reporter))
                .hasStatus(HttpStatus.FORBIDDEN);
        MvcTestResult removed = delete("/api/requests/" + key + "/approval/approvers/" + extraId, agent);
        assertThat(readAll(removed, "$.approvers[*].displayName")).containsExactlyInAnyOrder("部長", "担当者");
        assertThat(get("/api/requests/" + key, extra)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/requests/" + key + "/approval/approvers/" + extraId, agent))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(decide(key, "APPROVED", manager)).hasStatusOk();
        assertThat(addApprover(key, extraEmail, agent)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    @Requirement(id = "R69-0-373", value = "承認した承認者と、承認に要る数を保つのに要る承認者は外せない")
    void approversWhoApprovedAndTheLastNeededOnesStay() {
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
        String key = read(submit(), "$.key");
        String managerId = readAll(
                        get("/api/requests/" + key, manager), "$.approval.approvers[?(@.displayName == '部長')].id")
                .getFirst();
        String agentId = readAll(
                        get("/api/requests/" + key, agent), "$.approval.approvers[?(@.displayName == '担当者')].id")
                .getFirst();

        assertThat(delete("/api/requests/" + key + "/approval/approvers/" + agentId, agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String extraEmail = "approval" + RUNS.get() + ".second@example.com";
        signedIn(extraEmail, "係長", "CUSTOMER");
        inOneCompany("approval.reporter@example.com", extraEmail);
        assertThat(addApprover(key, extraEmail, agent)).hasStatusOk();
        assertThat(decide(key, "APPROVED", manager)).hasStatusOk();

        assertThat(delete("/api/requests/" + key + "/approval/approvers/" + managerId, agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete("/api/requests/" + key + "/approval/approvers/" + agentId, agent))
                .hasStatusOk();
        assertThat(readAll(get("/api/requests/" + key, agent), "$.approval.approvers[*].displayName"))
                .containsExactlyInAnyOrder("部長", "係長");
    }

    @Test
    @Requirement(id = "R69-0-374")
    void anAgentApproverMustHandleTheItService() {
        String key = read(submit(), "$.key");
        String outsiderEmail = "approval" + RUNS.get() + ".outsider@example.com";
        signedIn(outsiderEmail, "部外", "AGENT");
        handOnlyTo(itServiceKey, List.of(agentEmail), admin);

        assertThat(addApprover(key, outsiderEmail, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(askForApprovalOnArrival(
                        itServiceKey, List.of(managerEmail, outsiderEmail), "EVERY_REQUEST", 1, admin))
                .isEqualTo(400);
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
    }

    @Test
    @Requirement(id = "R69-0-374", value = "依頼ごとに足す承認者は有効なアカウントの 10 人までで、エージェントはそのサービスを扱う人、お客様はそのサービスを使える人に限る")
    void addedApproversHaveAnActiveAccountAndAreAtMostTen() {
        String key = read(submit(), "$.key");
        String deactivatedEmail = "approval" + RUNS.get() + ".left@example.com";
        signedIn(deactivatedEmail, "退職", "CUSTOMER");
        inOneCompany("approval.reporter@example.com", deactivatedEmail);
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", deactivatedEmail)
                .update();

        assertThat(addApprover(key, deactivatedEmail, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(addApprover(key, "not-an-email", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        for (int i = 3; i <= 10; i++) {
            String email = "approval" + RUNS.get() + ".board" + i + "@example.com";
            signedIn(email, "委員" + i, "CUSTOMER");
            inOneCompany("approval.reporter@example.com", email);
            assertThat(addApprover(key, email, agent)).hasStatusOk();
        }
        String eleventh = "approval" + RUNS.get() + ".board11@example.com";
        signedIn(eleventh, "委員11", "CUSTOMER");
        inOneCompany("approval.reporter@example.com", eleventh);
        assertThat(addApprover(key, eleventh, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get("/api/requests/" + key, agent), "$.approval.approvers[*].id"))
                .hasSize(10);
    }

    @Test
    @Requirement(id = "R69-0-374")
    void approversAreCustomersTheItServiceServes() {
        openPortalOnlyTo(itServiceKey, List.of("approval.reporter@example.com", managerEmail), List.of(), admin);
        String key = read(submit(), "$.key");

        assertThat(addApprover(key, "approval.stranger@example.com", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(askForApprovalOnArrival(
                        itServiceKey, List.of("approval.stranger@example.com"), "EVERY_REQUEST", 1, admin))
                .isEqualTo(400);
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail), "EVERY_REQUEST", 1, admin))
                .isEqualTo(200);
    }

    @Test
    @Requirement(id = "I10")
    void aCustomerApproverIsAddedOnlyFromTheReportersCompany() {
        String key = read(submit(), "$.key");
        String outsiderEmail = "approval" + RUNS.get() + ".other@example.com";
        String colleagueEmail = "approval" + RUNS.get() + ".colleague@example.com";
        RequestPostProcessor outsider = signedIn(outsiderEmail, "他社", "CUSTOMER");
        signedIn(colleagueEmail, "同僚", "CUSTOMER");
        inOneCompany(outsiderEmail);
        inOneCompany("approval.reporter@example.com", colleagueEmail);

        assertThat(addApprover(key, outsiderEmail, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/requests/" + key, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/approvals", outsider), "$[*].key")).doesNotContain(key);
        assertThat(addApprover(key, colleagueEmail, agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "I13", value = "お客様が報告した依頼では、報告者と同じ顧客企業にいないお客様の承認者は、その依頼を見ず、承認を求められず、承認に要る人数からも外れる")
    void aCustomerApproverOutsideTheReportersCompanyDropsOutOfTheApproval() {
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(managerEmail, agentEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
        String key = read(submit(), "$.key");
        assertThat(get("/api/requests/" + key, manager)).hasStatusOk();

        jdbc.sql("DELETE FROM organization_members WHERE user_id = (SELECT id FROM users WHERE email = :email)")
                .param("email", managerEmail)
                .update();
        inOneCompany(managerEmail);

        assertThat(get("/api/requests/" + key, manager)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/approvals", manager), "$[*].key")).doesNotContain(key);
        assertThat(decide(key, "APPROVED", manager)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/" + key, agent), "$.approval.approvers[*].displayName"))
                .containsExactly("担当者");

        String later = read(submit(), "$.key");
        assertThat(mailpit.receivedBy(managerEmail))
                .extracting(ReceivedMail::subject)
                .noneMatch(subject -> subject.contains(later));

        MvcTestResult approved = decide(key, "APPROVED", agent);
        assertThat(approved).hasStatusOk();
        assertThat(approved).bodyJson().extractingPath("$.status.name").isEqualTo("対応中");
    }

    @Test
    @Requirement(id = "R69-0-32")
    void onlyLeadsAndRegularMembersOfTheDepartmentApproveForTheStaff() {
        String contractorEmail = "approval" + RUNS.get() + ".contractor@example.com";
        signedIn(contractorEmail, "委託先", "AGENT");
        handOnlyTo(itServiceKey, List.of(agentEmail, contractorEmail), admin);
        setDepartmentRole(itServiceKey, contractorEmail, "CONTRACT");
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(contractorEmail), "EVERY_REQUEST", 1, admin))
                .isEqualTo(400);
        assertThat(askForApprovalOnArrival(
                        itServiceKey, List.of("approval.admin@example.com"), "EVERY_REQUEST", 1, admin))
                .isEqualTo(400);

        String key = read(submit(), "$.key");
        assertThat(addApprover(key, contractorEmail, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(addApprover(key, "approval.admin@example.com", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        setDepartmentRole(itServiceKey, contractorEmail, "LEAD");
        assertThat(addApprover(key, contractorEmail, agent)).hasStatusOk();

        setDepartmentRole(itServiceKey, agentEmail, "CONTRACT");
        assertThat(decide(key, "APPROVED", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(decide(key, "APPROVED", manager)).hasStatusOk();
    }

    private MvcTestResult addApprover(String key, String email, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/approval/approvers", Map.of("email", email), as);
    }

    @Test
    @Requirement(id = "R69-0-31", value = "依頼が承認を求めるステータスに入るたびに承認者へメールと画面で承認を頼み、ほかのステータスへ移すと承認待ちから外れる")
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
        String uri = "/api/services/" + itServiceKey + "/workflow";
        MvcTestResult workflow = get(uri, admin);
        List<Map<String, Object>> statuses = JsonPath.read(body(workflow), "$.statuses");
        statuses.getFirst().put("approval", null);
        assertThat(put(
                        uri,
                        Map.of(
                                "statuses",
                                statuses,
                                "initial",
                                0,
                                "transitions",
                                JsonPath.read(body(workflow), "$.transitions")),
                        admin))
                .hasStatusOk();

        MvcTestResult approved = decide(key, "APPROVED", manager);

        assertThat(approved).bodyJson().extractingPath("$.status.name").isEqualTo("対応中");
    }

    @Test
    @Requirement(id = "R69-0-216")
    void theWorkflowShowsWhoApprovesAndWhereRequestsGo() {
        MvcTestResult workflow = get("/api/services/" + itServiceKey + "/workflow", admin);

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
    @Requirement(id = "R69-0-216")
    void approversNeedAnAccount() {
        String uri = "/api/services/" + itServiceKey + "/workflow";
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
                                        "needed",
                                        1,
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
                                        "needed",
                                        1,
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
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "モニターを買いたい", "details", "", "answers", Map.of()),
                reporter);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return created;
    }

    private MvcTestResult decide(String key, String decision, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/approval", Map.of("decision", decision), as);
    }
}
