package com.example.backend.servicedesk.sla;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.domain.Priority;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class PlanSlaApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private int run;
    private String desk = "";
    private String service = "";
    private String standard = "";
    private String premium = "";
    private String type = "";
    private String company = "";
    private String organization = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet();
        admin = signedIn("plan-sla.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("plan-sla.agent@example.com", "担当者", "AGENT");
        customer = signedIn(customerEmail(), "プラン 花子", "CUSTOMER");
        desk = "PS" + run;
        assertThat(post("/api/services", Map.of("key", desk, "name", "メール " + desk, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        service = serviceIdOf(desk);
        standard = read(get("/api/service-catalog/" + service + "/offering", admin), "$.plans[0].id");
        premium = JsonPath.<List<String>>read(
                        body(post(
                                "/api/service-catalog/" + service + "/plans",
                                Map.of("name", "プレミアム", "description", "", "optionIds", List.of()),
                                admin)),
                        "$.plans[?(@.name == 'プレミアム')].id")
                .getFirst();
        type = read(
                post(
                        "/api/services/" + desk + "/request-types",
                        Map.of(
                                "name",
                                "メールの相談",
                                "description",
                                "",
                                "workCategory",
                                "SERVICE_REQUEST",
                                "fields",
                                List.of()),
                        admin),
                "$.id");
        company = read(post("/api/customer-companies", Map.of("name", "契約先 " + desk), admin), "$.id");
        organization =
                read(post("/api/organizations", Map.of("name", "本社 " + desk, "companyId", company), admin), "$.id");
        assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", customerEmail()), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-111")
    void anAdminSeesThePlansOfTheServicesTheDeskHandles() {
        assertThat(get(plansPath(), admin)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"planId": "%s", "planName": "標準", "serviceName": "メール %s", "aroundTheClock": false,
                  "goals": []},
                 {"planId": "%s", "planName": "プレミアム", "serviceName": "メール %s", "aroundTheClock": false,
                  "goals": []}]
                """.formatted(
                        standard, desk, premium, desk));
    }

    @Test
    @Requirement(id = "R69-0-111", value = "管理者はサービスのプランごとに SLA の目標と、営業時間を無視してすべての時間で測るかを決められ、変更は監査ログに残る")
    void anAdminSetsTheGoalsAndHoursOfAPlan() {
        String untilWork = defineMetric();
        String resolution = metricIdOf("解決");
        Map<String, Object> settings = Map.of(
                "aroundTheClock",
                true,
                "goals",
                List.of(goal(untilWork, "MEDIUM", 15), goal(untilWork, "HIGHEST", 5), goal(resolution, "MEDIUM", 120)));
        List<Map<String, Object>> sorted = new ArrayList<>(
                List.of(goal(untilWork, "HIGHEST", 5), goal(untilWork, "MEDIUM", 15), goal(resolution, "MEDIUM", 120)));
        sorted.sort(Comparator.comparing((Map<String, Object> goal) -> String.valueOf(goal.get("metricId")))
                .thenComparing(goal -> Priority.valueOf(String.valueOf(goal.get("priority")))));
        Map<String, Object> expected = Map.of(
                "planId",
                premium,
                "planName",
                "プレミアム",
                "serviceName",
                "メール " + desk,
                "aroundTheClock",
                true,
                "goals",
                sorted);

        MvcTestResult saved = put(planPath(premium), settings, admin);
        assertThat(saved).hasStatusOk();
        assertThat(JsonPath.<Object>read(body(saved), "$")).isEqualTo(expected);
        assertThat(JsonPath.<Object>read(body(get(plansPath(), admin)), "$[1]")).isEqualTo(expected);

        MvcTestResult log = get("/api/audit-log?area=SERVICES", admin);
        assertThat(readAll(log, "$.entries[?(@.action == 'SLA_GOALS_CHANGED')].subject"))
                .contains(desk + " / メール " + desk + " / プレミアム");
        String entry = "$.entries[?(@.subject == '" + desk + " / メール " + desk + " / プレミアム')]";
        List<Map<String, String>> changes = JsonPath.read(body(log), entry + ".changes[*]");
        assertThat(changes)
                .containsExactlyInAnyOrder(
                        Map.of("field", "slaCalendar", "before", "SERVICE", "after", "ALWAYS"),
                        Map.of("field", "sla.解決.MEDIUM", "before", "", "after", "120"),
                        Map.of("field", "sla.作業開始まで.HIGHEST", "before", "", "after", "5"),
                        Map.of("field", "sla.作業開始まで.MEDIUM", "before", "", "after", "15"));
    }

    @Test
    @Requirement(id = "R69-0-112", value = "プランの SLA の目標を変えられるのは管理者で、エージェントは見るだけ、ほかのサービスの指標や 0 分の目標は決められない")
    void planGoalsAreChangedByAdminsAndLeadsOfTheServiceThatOffersThePlan() {
        Map<String, Object> settings = Map.of("aroundTheClock", false, "goals", List.of());
        assertThat(get(plansPath(), agent)).hasStatusOk();
        assertThat(put(planPath(premium), settings, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/services/IT/plan-slas/" + premium, settings, admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(planPath(UUID.randomUUID().toString()), settings, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/services/NOPE/plan-slas", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(
                        planPath(premium),
                        Map.of(
                                "aroundTheClock",
                                false,
                                "goals",
                                List.of(goal(UUID.randomUUID().toString(), "MEDIUM", 15))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        planPath(premium),
                        Map.of("aroundTheClock", false, "goals", List.of(goal(metricIdOf("解決"), "MEDIUM", 0))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-113", value = "新しい依頼の SLA の目標は報告者に効いている契約のうちいちばん上位のプランで決まり、後で契約のプランを変えても変わらない")
    void theHighestPlanOfTheReportersContractsSetsTheGoalsOfANewRequest() {
        defineMetric();
        setPremiumGoals();
        contract(Map.of("serviceId", service, "companyId", company, "startsOn", "2000-01-01"));
        String premiumContract = contract(Map.of(
                "serviceId", service, "organizationId", organization, "startsOn", "2000-01-01", "planId", premium));

        String key = submit();

        assertThat(sla(key)).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "初回応答", "goalMinutes": 240},
                    {"metric": "解決", "goalMinutes": 120},
                    {"metric": "作業開始まで", "goalMinutes": 15}]}]
                """);
        MvcTestResult intake = get("/api/requests/" + key + "/intake", agent);
        assertThat(intake).bodyJson().extractingPath("$.appliedPlan").isEqualTo("プレミアム");
        assertThat(readAll(intake, "$.contracts[?(@.applied == true)].plan")).containsExactly("プレミアム");

        assertThat(put(
                        "/api/contracts/" + premiumContract + "/terms",
                        Map.of("planId", standard, "optionIds", List.of()),
                        admin))
                .hasStatusOk();
        assertThat(get("/api/requests/" + key + "/intake", agent))
                .bodyJson()
                .extractingPath("$.appliedPlan")
                .isEqualTo("プレミアム");
        assertThat(sla(submit())).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "初回応答"}, {"metric": "解決", "goalMinutes": 960},
                    {"metric": "作業開始まで", "goalMinutes": 60}]}]
                """);
    }

    @Test
    @Requirement(id = "R69-0-114", value = "依頼に当てはめたプランと契約とその組織は、依頼がある間は消せない")
    void theContractAndPlanThatARequestWasServedUnderStayWhileTheRequestDoes() {
        String premiumContract = contract(Map.of(
                "serviceId", service, "organizationId", organization, "startsOn", "2000-01-01", "planId", premium));
        String key = submit();
        assertThat(put(
                        "/api/contracts/" + premiumContract + "/terms",
                        Map.of("planId", standard, "optionIds", List.of()),
                        admin))
                .hasStatusOk();

        assertThat(delete("/api/service-plans/" + premium, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/contracts/" + premiumContract, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/organizations/" + organization, admin)).hasStatus(HttpStatus.CONFLICT);

        MvcTestResult intake = get("/api/requests/" + key + "/intake", agent);
        assertThat(intake).bodyJson().extractingPath("$.appliedPlan").isEqualTo("プレミアム");
    }

    @Test
    @Requirement(id = "R69-0-114")
    void aContractNoRequestUsedGoesWithItsOrganization() {
        contract(Map.of("serviceId", service, "organizationId", organization, "startsOn", "2000-01-01"));

        assertThat(delete("/api/organizations/" + organization, admin)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R69-0-113")
    void aRequestWithoutAnEffectiveContractHasNoPlan() {
        defineMetric();
        setPremiumGoals();
        contract(Map.of(
                "serviceId",
                service,
                "organizationId",
                organization,
                "startsOn",
                "2000-01-01",
                "endsOn",
                "2000-12-31",
                "planId",
                premium));

        String key = submit();

        assertThat(get("/api/requests/" + key + "/intake", agent))
                .bodyJson()
                .extractingPath("$.appliedPlan")
                .isNull();
        assertThat(sla(key)).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "初回応答"}, {"metric": "解決", "goalMinutes": 960},
                    {"metric": "作業開始まで", "goalMinutes": 60}]}]
                """);
    }

    @Test
    @Requirement(id = "R69-0-115", value = "エージェントは依頼に当てはめたプランでキューを絞れ、お客様はプランの一覧を見られない")
    void agentsNarrowTheQueueByThePlanOfTheRequests() {
        String contract = contract(Map.of(
                "serviceId", service, "organizationId", organization, "startsOn", "2000-01-01", "planId", premium));
        String onPremium = submit();
        assertThat(put(
                        "/api/contracts/" + contract + "/terms",
                        Map.of("planId", standard, "optionIds", List.of()),
                        admin))
                .hasStatusOk();
        String onStandard = submit();

        assertThat(readAll(get("/api/queue?itService=" + desk + "&plan=" + premium, agent), "$[*].key"))
                .containsExactly(onPremium);
        assertThat(readAll(get("/api/queue?itService=" + desk + "&plan=" + standard, agent), "$[*].key"))
                .containsExactly(onStandard);
        assertThat(readAll(
                        get("/api/queue?itService=" + desk + "&plan=" + standard + "&plan=" + premium, agent),
                        "$[*].key"))
                .containsExactlyInAnyOrder(onPremium, onStandard);
        assertThat(readAll(get("/api/queue?itService=" + desk + "&plan=" + UUID.randomUUID(), agent), "$[*].key"))
                .isEmpty();

        assertThat(readAll(get("/api/service-plans", agent), "$[?(@.serviceName == 'メール " + desk + "')].name"))
                .containsExactly("標準", "プレミアム");
        assertThat(get("/api/service-plans", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    private String defineMetric() {
        List<Map<String, Object>> metrics =
                new ArrayList<>(JsonPath.read(body(get("/api/services/" + desk + "/sla-metrics", admin)), "$.metrics"));
        metrics.add(Map.of(
                "name",
                "作業開始まで",
                "startsOn",
                "REQUEST_CREATED",
                "stopsOn",
                "WORK_STARTED",
                "pausedIn",
                List.of(),
                "goals",
                List.of(Map.of("priority", "MEDIUM", "targetMinutes", 60))));
        assertThat(put("/api/services/" + desk + "/sla-metrics", Map.of("metrics", metrics), admin))
                .hasStatusOk();
        return metricIdOf("作業開始まで");
    }

    private String metricIdOf(String name) {
        List<String> ids = readAll(
                get("/api/services/" + desk + "/sla-metrics", admin), "$.metrics[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    private void setPremiumGoals() {
        assertThat(put(
                        planPath(premium),
                        Map.of(
                                "aroundTheClock",
                                false,
                                "goals",
                                List.of(
                                        goal(metricIdOf("解決"), "MEDIUM", 120),
                                        goal(metricIdOf("作業開始まで"), "MEDIUM", 15))),
                        admin))
                .hasStatusOk();
    }

    private String contract(Map<String, Object> body) {
        MvcTestResult created = post("/api/contracts", body, admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + desk + "/requests",
                Map.of("requestTypeId", type, "summary", "メールが届かない", "details", "", "answers", Map.of()),
                customer);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult sla(String key) {
        return get("/api/sla?requests=" + key, agent);
    }

    private String customerEmail() {
        return "plan-sla" + run + ".customer@example.com";
    }

    private String plansPath() {
        return "/api/services/" + desk + "/plan-slas";
    }

    private String planPath(String plan) {
        return plansPath() + "/" + plan;
    }

    private static Map<String, Object> goal(String metricId, String priority, int minutes) {
        return Map.of("metricId", metricId, "priority", priority, "targetMinutes", minutes);
    }
}
