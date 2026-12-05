package com.example.backend.servicedesk.slagoal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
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
        assertThat(post("/api/support-desks", Map.of("key", desk, "name", "窓口 " + desk, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        service = read(
                post(
                        "/api/services",
                        Map.of("name", "メール " + desk, "description", "", "tier", "TIER_2", "supportDesk", desk),
                        admin),
                "$.id");
        standard = read(get("/api/services/" + service + "/offering", admin), "$.plans[0].id");
        premium = JsonPath.<List<String>>read(
                        body(post(
                                "/api/services/" + service + "/plans",
                                Map.of("name", "プレミアム", "description", "", "optionIds", List.of()),
                                admin)),
                        "$.plans[?(@.name == 'プレミアム')].id")
                .getFirst();
        type = read(
                post(
                        "/api/support-desks/" + desk + "/request-types",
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
        assertThat(put(
                        "/api/support-desks/" + desk + "/request-types/" + type + "/service",
                        Map.of("serviceId", service),
                        admin))
                .hasStatusOk();
        company = read(post("/api/customer-companies", Map.of("name", "契約先 " + desk), admin), "$.id");
        organization =
                read(post("/api/organizations", Map.of("name", "本社 " + desk, "companyId", company), admin), "$.id");
        assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", customerEmail()), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void anAdminSeesThePlansOfTheServicesTheDeskHandles() {
        assertThat(get(plansPath(), admin)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"planId": "%s", "planName": "標準", "serviceName": "メール %s", "aroundTheClock": false,
                  "goals": [], "metricGoals": []},
                 {"planId": "%s", "planName": "プレミアム", "serviceName": "メール %s", "aroundTheClock": false,
                  "goals": [], "metricGoals": []}]
                """.formatted(
                        standard, desk, premium, desk));
    }

    @Test
    void anAdminSetsTheGoalsAndHoursOfAPlan() {
        defineMetric();
        Map<String, Object> settings = Map.of(
                "aroundTheClock",
                true,
                "goals",
                List.of(goal("RESOLUTION", "MEDIUM", 120)),
                "metricGoals",
                List.of(
                        Map.of("metric", "作業開始まで", "priority", "MEDIUM", "targetMinutes", 15),
                        Map.of("metric", "作業開始まで", "priority", "HIGHEST", "targetMinutes", 5)));
        String expected = """
                {"planId": "%s", "planName": "プレミアム", "serviceName": "メール %s", "aroundTheClock": true,
                 "goals": [{"metric": "RESOLUTION", "priority": "MEDIUM", "targetMinutes": 120}],
                 "metricGoals": [{"metric": "作業開始まで", "priority": "HIGHEST", "targetMinutes": 5},
                                 {"metric": "作業開始まで", "priority": "MEDIUM", "targetMinutes": 15}]}
                """.formatted(premium, desk);

        assertThat(put(planPath(premium), settings, admin))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo(expected);
        assertThat(get(plansPath(), admin))
                .bodyJson()
                .extractingPath("$[1]")
                .isEqualTo(JsonPath.parse(expected).json());

        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        assertThat(readAll(log, "$.entries[?(@.action == 'SLA_GOALS_CHANGED')].subject"))
                .contains(desk + " / メール " + desk + " / プレミアム");
        String entry = "$.entries[?(@.subject == '" + desk + " / メール " + desk + " / プレミアム')]";
        List<Map<String, String>> calendars = JsonPath.read(body(log), entry + ".changes[?(@.field == 'slaCalendar')]");
        assertThat(calendars)
                .containsExactly(Map.of("field", "slaCalendar", "before", "SUPPORT_DESK", "after", "ALWAYS"));
        List<Map<String, String>> metricGoals =
                JsonPath.read(body(log), entry + ".changes[?(@.field == 'slaMetricGoals')]");
        assertThat(metricGoals)
                .containsExactly(
                        Map.of("field", "slaMetricGoals", "before", "", "after", "作業開始まで: HIGHEST 5 分 / MEDIUM 15 分"));
    }

    @Test
    void planGoalsAreForAdminsAndTheDeskThatHandlesThePlan() {
        Map<String, Object> settings = Map.of("aroundTheClock", false, "goals", List.of(), "metricGoals", List.of());
        assertThat(get(plansPath(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(planPath(premium), settings, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/support-desks/IT/plan-slas/" + premium, settings, admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(planPath(UUID.randomUUID().toString()), settings, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/support-desks/NOPE/plan-slas", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(
                        planPath(premium),
                        Map.of(
                                "aroundTheClock",
                                false,
                                "goals",
                                List.of(),
                                "metricGoals",
                                List.of(Map.of("metric", "無い指標", "priority", "MEDIUM", "targetMinutes", 15))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        planPath(premium),
                        Map.of(
                                "aroundTheClock",
                                false,
                                "goals",
                                List.of(goal("RESOLUTION", "MEDIUM", 0)),
                                "metricGoals",
                                List.of()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theHighestPlanOfTheReportersContractsSetsTheGoalsOfANewRequest() {
        defineMetric();
        setPremiumGoals();
        contract(Map.of("serviceId", service, "companyId", company, "startsOn", "2000-01-01"));
        String premiumContract = contract(Map.of(
                "serviceId", service, "organizationId", organization, "startsOn", "2000-01-01", "planId", premium));

        String key = submit();

        assertThat(sla(key)).bodyJson().isLenientlyEqualTo("""
                [{"clocks": [
                    {"metric": "FIRST_RESPONSE", "goalMinutes": 240},
                    {"metric": "RESOLUTION", "goalMinutes": 120}]}]
                """);
        assertThat(get("/api/requests/" + key + "/custom-sla", agent))
                .bodyJson()
                .isLenientlyEqualTo("""
                [{"metric": "作業開始まで", "goalMinutes": 15}]""");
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
                [{"clocks": [{"metric": "FIRST_RESPONSE"}, {"metric": "RESOLUTION", "goalMinutes": 960}]}]
                """);
    }

    @Test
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
                [{"clocks": [{"metric": "FIRST_RESPONSE"}, {"metric": "RESOLUTION", "goalMinutes": 960}]}]
                """);
    }

    @Test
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

        assertThat(readAll(get("/api/queue?supportDesk=" + desk + "&plan=" + premium, agent), "$[*].key"))
                .containsExactly(onPremium);
        assertThat(readAll(get("/api/queue?supportDesk=" + desk + "&plan=" + standard, agent), "$[*].key"))
                .containsExactly(onStandard);
        assertThat(readAll(
                        get("/api/queue?supportDesk=" + desk + "&plan=" + standard + "&plan=" + premium, agent),
                        "$[*].key"))
                .containsExactlyInAnyOrder(onPremium, onStandard);
        assertThat(readAll(get("/api/queue?supportDesk=" + desk + "&plan=" + UUID.randomUUID(), agent), "$[*].key"))
                .isEmpty();

        assertThat(readAll(get("/api/service-plans", agent), "$[?(@.serviceName == 'メール " + desk + "')].name"))
                .containsExactly("標準", "プレミアム");
        assertThat(get("/api/service-plans", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    private void defineMetric() {
        assertThat(put(
                        "/api/support-desks/" + desk + "/sla-metrics",
                        Map.of(
                                "metrics",
                                List.of(Map.of(
                                        "name",
                                        "作業開始まで",
                                        "startsOn",
                                        "REQUEST_CREATED",
                                        "stopsOn",
                                        "WORK_STARTED",
                                        "pausedIn",
                                        List.of(),
                                        "goals",
                                        List.of(Map.of("priority", "MEDIUM", "targetMinutes", 60))))),
                        admin))
                .hasStatusOk();
    }

    private void setPremiumGoals() {
        assertThat(put(
                        planPath(premium),
                        Map.of(
                                "aroundTheClock",
                                false,
                                "goals",
                                List.of(goal("RESOLUTION", "MEDIUM", 120)),
                                "metricGoals",
                                List.of(Map.of("metric", "作業開始まで", "priority", "MEDIUM", "targetMinutes", 15))),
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
                "/api/support-desks/" + desk + "/requests",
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
        return "/api/support-desks/" + desk + "/plan-slas";
    }

    private String planPath(String plan) {
        return plansPath() + "/" + plan;
    }

    private static Map<String, Object> goal(String metric, String priority, int minutes) {
        return Map.of("metric", metric, "priority", priority, "targetMinutes", minutes);
    }
}
