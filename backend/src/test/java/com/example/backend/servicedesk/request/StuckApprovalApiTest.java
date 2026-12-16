package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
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

class StuckApprovalApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor reporter;
    private RequestPostProcessor manager;
    private String reporterEmail = "";
    private String managerEmail = "";
    private String colleagueEmail = "";
    private String agentEmail = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        reporterEmail = "stuck" + run + ".reporter@example.com";
        managerEmail = "stuck" + run + ".manager@example.com";
        colleagueEmail = "stuck" + run + ".colleague@example.com";
        agentEmail = "stuck" + run + ".agent@example.com";
        admin = signedIn("stuck.admin@example.com", "管理者", "ADMIN");
        agent = signedIn(agentEmail, "担当者", "AGENT");
        reporter = signedIn(reporterEmail, "アリス", "CUSTOMER");
        manager = signedIn(managerEmail, "部長", "CUSTOMER");
        signedIn(colleagueEmail, "課長", "CUSTOMER");
        inOneCompany(reporterEmail, managerEmail, colleagueEmail);
        itServiceKey = "ST" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "止まる承認", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "購入", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(
            id = "R71-1-1",
            value = "承認待ちの依頼で、まだ決めていない承認者と代理人の誰も承認できないか、必要な数の承認がもう集まっているとき、スタッフには依頼とキューにその承認が止まっていると出て、お客様には出ない")
    void aWorkflowApproverOfAnotherCompanyLeavesTheApprovalStuckForTheStaffToSee() {
        String outsiderEmail = "stuck" + RUNS.get() + ".outsider@example.com";
        signedIn(outsiderEmail, "他社", "CUSTOMER");
        inOneCompany(outsiderEmail);
        approvalOnArrival(List.of(outsiderEmail), 1);

        String key = submit();

        assertThat(stuck(key, agent)).isTrue();
        assertThat(stuckInQueue(key)).containsExactly(true);
        assertThat(stuck(key, reporter)).isFalse();
    }

    @Test
    @Requirement(id = "R71-1-1")
    void anApprovalThatCanStillMoveOnIsNotStuck() {
        approvalOnArrival(List.of(managerEmail, agentEmail), 1);

        String key = submit();

        assertThat(stuck(key, agent)).isFalse();
        assertThat(stuckInQueue(key)).containsExactly(false);
    }

    @Test
    @Requirement(id = "R71-1-1")
    void theLastApproverLeavingAfterTheFirstApprovalLeavesItStuck() {
        approvalOnArrival(List.of(managerEmail, colleagueEmail), 2);
        String key = submit();
        assertThat(decide(key, "APPROVED", manager)).hasStatusOk();
        assertThat(stuck(key, agent)).isFalse();

        leaveEveryOrganization(colleagueEmail);

        assertThat(stuck(key, agent)).isTrue();
    }

    @Test
    @Requirement(id = "R71-1-1")
    void theReporterLeavingTheirOrganizationLeavesItStuck() {
        approvalOnArrival(List.of(managerEmail), 1);
        String key = submit();
        assertThat(stuck(key, agent)).isFalse();

        leaveEveryOrganization(reporterEmail);

        assertThat(stuck(key, agent)).isTrue();
    }

    @Test
    @Requirement(id = "R71-1-2", value = "止まった承認は、スタッフが承認できる承認者を足すと止まっていなくなり、足した人の承認で先へ進む")
    void addingAnApproverWhoMayApproveMovesAStuckApprovalOn() {
        approvalOnArrival(List.of(agentEmail), 1);
        String key = submit();
        setDepartmentRole(itServiceKey, agentEmail, "CONTRACT");
        assertThat(stuck(key, agent)).isTrue();

        String otherEmail = "stuck" + RUNS.get() + ".other@example.com";
        RequestPostProcessor other = signedIn(otherEmail, "別の担当者", "AGENT");
        setDepartmentRole(itServiceKey, otherEmail, "REGULAR");
        assertThat(post("/api/requests/" + key + "/approval/approvers", Map.of("email", otherEmail), agent))
                .hasStatusOk();

        assertThat(stuck(key, agent)).isFalse();
        MvcTestResult approved = decide(key, "APPROVED", other);
        assertThat(approved).hasStatusOk();
        assertThat(approved).bodyJson().extractingPath("$.approval").isNull();
    }

    private void approvalOnArrival(List<String> approvers, int needed) {
        assertThat(askForApprovalOnArrival(itServiceKey, approvers, "EVERY_REQUEST", needed, admin))
                .isEqualTo(200);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "モニターを買いたい", "details", "", "answers", Map.of()),
                reporter);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private boolean stuck(String key, RequestPostProcessor as) {
        MvcTestResult request = get("/api/requests/" + key, as);
        assertThat(request).hasStatusOk();
        return JsonPath.<Boolean>read(body(request), "$.approval.stuck");
    }

    private List<Object> stuckInQueue(String key) {
        MvcTestResult queue = get("/api/queue?status=WAITING_FOR_SUPPORT", agent);
        assertThat(queue).hasStatusOk();
        return JsonPath.read(body(queue), "$[?(@.key == '" + key + "')].approval.stuck");
    }

    private void leaveEveryOrganization(String email) {
        jdbc.sql("DELETE FROM organization_members WHERE user_id = (SELECT id FROM users WHERE email = :email)")
                .param("email", email)
                .update();
    }

    private MvcTestResult decide(String key, String decision, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/approval", Map.of("decision", decision), as);
    }
}
