package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class WorkCategoryApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDeskKey = "";
    private String incidentType = "";
    private String problemType = "";
    private String serviceType = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("itsm.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("itsm.agent@example.com", "担当者", "AGENT");
        alice = signedIn("itsm.alice@example.com", "アリス", "CUSTOMER");
        supportDeskKey = createSupportDesk();
        incidentType = createType(supportDeskKey, "障害", "INCIDENT");
        problemType = createType(supportDeskKey, "問題", "PROBLEM");
        serviceType = createType(supportDeskKey, "相談", "SERVICE_REQUEST");
    }

    @Test
    void adminsSetTheWorkCategoryOfARequestType() {
        String uri = "/api/support-desks/" + supportDeskKey + "/request-types/" + serviceType;

        assertThat(get(uri, admin)).bodyJson().extractingPath("$.workCategory").isEqualTo("SERVICE_REQUEST");
        assertThat(put(uri, requestType("相談", "CHANGE"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.workCategory")
                .isEqualTo("CHANGE");
        assertThat(put(uri, requestType("相談", "INCIDENT"), agent)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void customersAreNotOfferedProblemTypes() {
        String types = "/api/support-desks/" + supportDeskKey + "/request-types";

        assertThat(readAll(get(types, alice), "$[*].name")).containsExactly("障害", "相談");
        assertThat(readAll(get(types, agent), "$[*].name")).containsExactly("障害", "問題", "相談");
        assertThat(get(types + "/" + problemType, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(problemType, alice)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(problemType, agent))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.workCategory")
                .isEqualTo("PROBLEM");
    }

    @Test
    void requestsKeepTheCategoryTheyWereSubmittedWith() {
        String incident = key(submit(incidentType, alice));
        String question = key(submit(serviceType, alice));

        assertThat(put(
                        "/api/support-desks/" + supportDeskKey + "/request-types/" + incidentType,
                        requestType("障害", "SERVICE_REQUEST"),
                        admin))
                .hasStatusOk();

        assertThat(get("/api/requests/" + incident, alice))
                .bodyJson()
                .extractingPath("$.workCategory")
                .isEqualTo("INCIDENT");
        assertThat(queue("supportDesk=" + supportDeskKey + "&workCategory=INCIDENT"))
                .containsExactly(incident);
        assertThat(queue("supportDesk=" + supportDeskKey + "&workCategory=SERVICE_REQUEST&workCategory=INCIDENT"))
                .containsExactlyInAnyOrder(incident, question);
    }

    @Test
    void agentsLinkIncidentsToAProblem() {
        String problem = key(submit(problemType, agent));
        String first = key(submit(incidentType, alice));
        String second = key(submit(incidentType, alice));

        assertThat(link(first, problem, agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.problem")
                .isEqualTo(problem);
        assertThat(link(first, problem, agent)).hasStatusOk();
        assertThat(link(second, problem, agent)).hasStatusOk();

        assertThat(readAll(get("/api/requests/" + problem + "/incidents", agent), "$[*].key"))
                .containsExactly(second, first);
        assertThat(get("/api/requests/" + first, alice))
                .bodyJson()
                .extractingPath("$.problem")
                .isNull();
        assertThat(readAll(get("/api/requests/" + first + "/activity", agent), "$[*].change.type"))
                .containsExactly("PROBLEM_LINKED");
        assertThat(readAll(get("/api/requests/" + first + "/activity", alice), "$[*].change.type"))
                .isEmpty();

        assertThat(link(first, null, agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.problem")
                .isNull();
        assertThat(readAll(get("/api/requests/" + problem + "/incidents", agent), "$[*].key"))
                .containsExactly(second);
        MvcTestResult history = get("/api/requests/" + first + "/activity", agent);
        assertThat(history).bodyJson().extractingPath("$[0].change.from").isNull();
        assertThat(history).bodyJson().extractingPath("$[0].change.to").isEqualTo(problem);
        assertThat(history).bodyJson().extractingPath("$[1].change.from").isEqualTo(problem);
        assertThat(history).bodyJson().extractingPath("$[1].change.to").isNull();
    }

    @Test
    void onlyIncidentsLinkAndOnlyToProblemsOfTheirSupportDesk() {
        String problem = key(submit(problemType, agent));
        String incident = key(submit(incidentType, alice));
        String question = key(submit(serviceType, alice));
        String otherSupportDesk = createSupportDesk();
        String foreignProblem = key(submit(otherSupportDesk, createType(otherSupportDesk, "問題", "PROBLEM"), agent));

        assertThat(link(question, problem, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(incident, question, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(incident, foreignProblem, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(incident, supportDeskKey + "-999", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(incident, problem, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + problem + "/incidents", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + incident, agent))
                .bodyJson()
                .extractingPath("$.problem")
                .isNull();
    }

    private String createSupportDesk() {
        String key = "ITSM" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", key, "name", "ITSM " + key, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        return key;
    }

    private String createType(String supportDesk, String name, String category) {
        MvcTestResult created =
                post("/api/support-desks/" + supportDesk + "/request-types", requestType(name, category), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private static Map<String, Object> requestType(String name, String category) {
        return Map.of("name", name, "description", "", "workCategory", category, "fields", List.of());
    }

    private MvcTestResult submit(String typeId, RequestPostProcessor as) {
        return submit(supportDeskKey, typeId, as);
    }

    private MvcTestResult submit(String supportDesk, String typeId, RequestPostProcessor as) {
        return post(
                "/api/support-desks/" + supportDesk + "/requests",
                Map.of("requestTypeId", typeId, "summary", "メールが送れない", "details", "", "answers", Map.of()),
                as);
    }

    private static String key(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return read(result, "$.key");
    }

    private MvcTestResult link(String incident, @Nullable String problem, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("problem", problem);
        return put("/api/requests/" + incident + "/problem", body, as);
    }

    private List<String> queue(String query) {
        MvcTestResult result = get("/api/queue?" + query, agent);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].key");
    }
}
