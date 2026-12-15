package com.example.backend.itsm.change;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ChangePlanApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();
    private static final Instant BASE = Instant.parse("2031-01-01T00:00:00Z");

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String managerEmail = "";
    private String itServiceKey = "";
    private String changeType = "";
    private String serviceType = "";
    private Instant base = BASE;

    @BeforeEach
    void setUp() {
        int run = KEYS.incrementAndGet();
        base = BASE.plusSeconds(86_400L * 365 * run);
        managerEmail = "change" + run + ".manager@example.com";
        admin = signedIn("change.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("change.agent@example.com", "担当者", "AGENT");
        alice = signedIn("change.alice@example.com", "アリス", "CUSTOMER");
        signedIn(managerEmail, "部長", "CUSTOMER");
        itServiceKey = "CHG" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "変更", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        changeType = createType("サーバーの更新", "CHANGE");
        serviceType = createType("相談", "SERVICE_REQUEST");
    }

    @Test
    @Requirement(id = "R69-0-336", value = "変更の計画を変えると、依頼の履歴にリスクとともに残り、お客様には計画も履歴も見えない")
    void agentsPlanAChangeThatOnlyStaffSee() {
        String change = submit(changeType, agent);

        assertThat(plan(change, "MEDIUM", at(10), at(12), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.plan")
                .isEqualTo(Map.of("risk", "MEDIUM", "start", at(10).toString(), "end", at(12).toString()));
        assertThat(plan(change, "MEDIUM", at(10), at(12), agent)).hasStatusOk();
        assertThat(plan(change, "HIGH", at(10), at(12), agent)).hasStatusOk();

        assertThat(readAll(get("/api/requests/" + change + "/activity", agent), "$[*].change.risk"))
                .containsExactly("MEDIUM", "HIGH");
        assertThat(readAll(get("/api/requests/" + change + "/activity", agent), "$[*].change.type"))
                .containsExactly("CHANGE_PLANNED", "CHANGE_PLANNED");
        assertThat(plan(change, "LOW", at(10), at(12), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + change, agent)).bodyJson().doesNotHavePath("$.changePlan");
    }

    @Test
    @Requirement(id = "R69-0-336")
    void customersDoNotSeeThePlanOfTheirRequest() {
        String change = submit(changeType, alice);
        assertThat(plan(change, "LOW", at(1), at(2), agent)).hasStatusOk();

        assertThat(get("/api/requests/" + change + "/change-record", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get("/api/requests/" + change + "/activity", alice), "$[*].change.type"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-335", value = "変更の実施の時間帯は、終わりが始まりより後で、長さは 30 日まで")
    void onlyAChangeWithAShortForwardWindowIsPlanned() {
        String change = submit(changeType, agent);
        String question = submit(serviceType, alice);

        assertThat(plan(question, "LOW", at(1), at(2), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(plan(change, "LOW", at(2), at(2), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(plan(change, "LOW", at(2), at(1), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(plan(change, "LOW", at(0), at(30 * 24), agent)).hasStatusOk();
        assertThat(plan(change, "LOW", at(0), at(30 * 24 + 1), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        "/api/requests/" + change + "/change-record",
                        Map.of("type", "NORMAL", "rollbackPlan", "", "plan", Map.of("risk", "LOW")),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-337", value = "変更の予定表は、期間に実施する変更を始まりの順に並べて時間帯の重なる変更を示し、担当しないサービスの変更は出さない")
    void theScheduleShowsChangesInTheWindowAndWhichOnesOverlap() {
        String early = submit(changeType, agent);
        String late = submit(changeType, agent);
        String apart = submit(changeType, agent);
        String outside = submit(changeType, agent);
        submit(changeType, agent);
        plan(early, "LOW", at(10), at(14), agent);
        plan(late, "HIGH", at(13), at(16), agent);
        plan(apart, "MEDIUM", at(16), at(18), agent);
        plan(outside, "LOW", at(48), at(50), agent);

        MvcTestResult schedule = schedule(at(0), at(24), agent);

        assertThat(schedule).hasStatusOk();
        assertThat(readAll(schedule, "$[*].key")).containsExactly(early, late, apart);
        assertThat(schedule).bodyJson().extractingPath("$[0].overlaps").isEqualTo(List.of(late));
        assertThat(schedule).bodyJson().extractingPath("$[1].overlaps").isEqualTo(List.of(early));
        assertThat(schedule).bodyJson().extractingPath("$[2].overlaps").isEqualTo(List.of());
        assertThat(readAll(schedule(at(14), at(16), agent), "$[*].key")).containsExactly(late);

        handOnlyTo(itServiceKey, List.of("change.agent@example.com"), admin);
        RequestPostProcessor outsider = signedIn("change.outsider@example.com", "別の担当者", "AGENT");
        assertThat(readAll(schedule(at(0), at(24), agent), "$[*].key")).containsExactly(early, late, apart);
        assertThat(readAll(schedule(at(0), at(24), outsider), "$[*].key")).doesNotContain(early, late, apart);
    }

    @Test
    @Requirement(id = "R69-0-338", value = "変更の予定表はスタッフだけが見られ、期間は 92 日まで")
    void theScheduleIsForStaffAndSpansUpToAQuarter() {
        assertThat(schedule(at(0), at(24), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(schedule(at(24), at(24), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(schedule(at(0), at(92 * 24), agent)).hasStatusOk();
        assertThat(schedule(at(0), at(92 * 24 + 1), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-389")
    void aRequestPassesEveryApprovalInARowThatDoesNotCoverIt() {
        askForHighRiskApprovals(Map.of(0, 1, 1, 2));

        String question = submit(serviceType, alice);

        assertThat(statusOf(question)).isEqualTo("WAITING_FOR_CUSTOMER");
    }

    @Test
    void approvalsThatLeadToEachOtherStopAfterOneRound() {
        askForHighRiskApprovals(Map.of(0, 1, 1, 0));

        String question = submit(serviceType, alice);

        assertThat(statusOf(question)).isEqualTo("WAITING_FOR_SUPPORT");
    }

    private void askForHighRiskApprovals(Map<Integer, Integer> approvedByPosition) {
        String uri = "/api/services/" + itServiceKey + "/workflow";
        MvcTestResult workflow = get(uri, admin);
        List<Map<String, Object>> statuses = JsonPath.read(body(workflow), "$.statuses");
        approvedByPosition.forEach((position, approved) -> statuses.get(position)
                .put(
                        "approval",
                        Map.of(
                                "approvers",
                                List.of(Map.of("email", managerEmail)),
                                "needed",
                                1,
                                "approved",
                                approved,
                                "declined",
                                3,
                                "scope",
                                "HIGH_RISK_CHANGES")));
        Object initial = JsonPath.read(body(workflow), "$.initial");
        Object transitions = JsonPath.read(body(workflow), "$.transitions");
        assertThat(put(uri, Map.of("statuses", statuses, "initial", initial, "transitions", transitions), admin))
                .hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-389", value = "承認の対象を「リスクの高い変更」にした手順では、リスクの高い変更だけが承認を待ち、ほかの依頼は承認の手順を通り過ぎる")
    void onlyHighRiskChangesWaitForAHighRiskApproval() {
        askForApprovalOnArrival(itServiceKey, List.of(managerEmail), "HIGH_RISK_CHANGES", admin);
        String risky = submit(changeType, agent);
        String routine = submit(changeType, agent);
        String question = submit(serviceType, alice);

        assertThat(statusOf(risky)).isEqualTo("IN_PROGRESS");
        assertThat(statusOf(question)).isEqualTo("IN_PROGRESS");

        plan(risky, "HIGH", at(1), at(2), agent);
        plan(routine, "MEDIUM", at(1), at(2), agent);
        assertThat(transition(risky, "WAITING_FOR_SUPPORT", agent)).hasStatusOk();
        assertThat(transition(routine, "WAITING_FOR_SUPPORT", agent)).hasStatusOk();

        assertThat(statusOf(risky)).isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(get("/api/requests/" + risky, agent))
                .bodyJson()
                .extractingPath("$.approval.approvers[0].displayName")
                .isEqualTo("部長");
        assertThat(statusOf(routine)).isEqualTo("IN_PROGRESS");
        assertThat(get("/api/requests/" + routine, agent))
                .bodyJson()
                .extractingPath("$.approval")
                .isNull();
        assertThat(readAll(get("/api/requests/" + routine + "/activity", agent), "$[*].change.to.category"))
                .containsExactly("IN_PROGRESS", "WAITING_FOR_SUPPORT", "IN_PROGRESS");
    }

    private Instant at(int hours) {
        return base.plusSeconds(3600L * hours);
    }

    private String createType(String name, String category) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String typeId, RequestPostProcessor as) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "OS を更新する", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult plan(String key, String risk, Instant start, Instant end, RequestPostProcessor as) {
        return put(
                "/api/requests/" + key + "/change-record",
                Map.of(
                        "type",
                        "NORMAL",
                        "rollbackPlan",
                        "",
                        "plan",
                        Map.of("risk", risk, "start", start.toString(), "end", end.toString())),
                as);
    }

    private MvcTestResult schedule(Instant from, Instant to, RequestPostProcessor as) {
        return get("/api/changes?from=" + from + "&to=" + to, as);
    }

    private String statusOf(String key) {
        return read(get("/api/requests/" + key, agent), "$.status.category");
    }
}
