package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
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
    private String itServiceKey = "";
    private String incidentType = "";
    private String problemType = "";
    private String serviceType = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("itsm.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("itsm.agent@example.com", "担当者", "AGENT");
        alice = signedIn("itsm.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = createItService();
        incidentType = createType(itServiceKey, "障害", "INCIDENT");
        problemType = createType(itServiceKey, "問題", "PROBLEM");
        serviceType = createType(itServiceKey, "相談", "SERVICE_REQUEST");
    }

    @Test
    @Requirement(id = "R69-0-378", value = "管理者はリクエストタイプの作業の分類 (インシデント・サービス要求・問題・変更) を決められ、エージェントは決められない")
    void adminsSetTheWorkCategoryOfARequestType() {
        String uri = "/api/services/" + itServiceKey + "/request-types/" + serviceType;

        assertThat(get(uri, admin)).bodyJson().extractingPath("$.workCategory").isEqualTo("SERVICE_REQUEST");
        assertThat(put(uri, requestType("相談", "CHANGE"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.workCategory")
                .isEqualTo("CHANGE");
        assertThat(put(uri, requestType("相談", "INCIDENT"), agent)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-4", value = "依頼はそのサービスのリクエストタイプでだけ出せ、お客様は作業の分類が問題のリクエストタイプでは依頼を出せない")
    void customersAreNotOfferedProblemTypes() {
        String types = "/api/services/" + itServiceKey + "/request-types";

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
    @Requirement(id = "R69-0-3")
    void requestsKeepTheCategoryTheyWereSubmittedWith() {
        String incident = key(submit(incidentType, alice));
        String question = key(submit(serviceType, alice));

        assertThat(put(
                        "/api/services/" + itServiceKey + "/request-types/" + incidentType,
                        requestType("障害", "SERVICE_REQUEST"),
                        admin))
                .hasStatusOk();

        assertThat(get("/api/requests/" + incident, alice))
                .bodyJson()
                .extractingPath("$.workCategory")
                .isEqualTo("INCIDENT");
        assertThat(queue("itService=" + itServiceKey + "&workCategory=INCIDENT"))
                .containsExactly(incident);
        assertThat(queue("itService=" + itServiceKey + "&workCategory=SERVICE_REQUEST&workCategory=INCIDENT"))
                .containsExactlyInAnyOrder(incident, question);
    }

    @Test
    @Requirement(id = "R69-0-55")
    void anIncidentHasOneCauseAndAProblemOneFix() {
        String problem = key(submit(problemType, agent));
        String otherProblem = key(submit(problemType, agent));
        String first = key(submit(incidentType, alice));
        String second = key(submit(incidentType, alice));
        String change = key(submit(createType(itServiceKey, "変更", "CHANGE"), agent));

        assertThat(link(first, "CAUSED_BY", problem, agent)).hasStatusOk();
        assertThat(link(second, "CAUSED_BY", problem, agent)).hasStatusOk();
        assertThat(link(problem, "FIXED_BY", change, agent)).hasStatusOk();
        assertThat(links(problem))
                .containsExactlyInAnyOrder(
                        "CAUSED_BY INWARD " + first, "CAUSED_BY INWARD " + second, "FIXED_BY OUTWARD " + change);

        assertThat(link(first, "CAUSED_BY", otherProblem, agent)).hasStatusOk();

        assertThat(links(first)).containsExactly("CAUSED_BY OUTWARD " + otherProblem);
        assertThat(links(problem))
                .containsExactlyInAnyOrder("CAUSED_BY INWARD " + second, "FIXED_BY OUTWARD " + change);
    }

    @Test
    @Requirement(id = "R69-0-376", value = "原因の関連付けはインシデントから問題へ、修正の関連付けは問題から変更へだけ結べる")
    void onlyAnIncidentIsCausedByAProblemAndOnlyAProblemIsFixedByAChange() {
        String problem = key(submit(problemType, agent));
        String incident = key(submit(incidentType, alice));
        String question = key(submit(serviceType, alice));
        String otherItService = createItService();
        String foreignProblem = key(submit(otherItService, createType(otherItService, "問題", "PROBLEM"), agent));

        assertThat(link(question, "CAUSED_BY", problem, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(incident, "CAUSED_BY", question, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(problem, "FIXED_BY", incident, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(incident, "FIXED_BY", problem, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(incident, "CAUSED_BY", problem, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(link(incident, "CAUSED_BY", foreignProblem, agent)).hasStatusOk();
        assertThat(links(incident)).containsExactly("CAUSED_BY OUTWARD " + foreignProblem);
    }

    private String createItService() {
        String key = "ITSM" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", key, "name", "ITSM " + key, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        return key;
    }

    private String createType(String itService, String name, String category) {
        MvcTestResult created =
                post("/api/services/" + itService + "/request-types", requestType(name, category), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private static Map<String, Object> requestType(String name, String category) {
        return Map.of("name", name, "description", "", "workCategory", category, "fields", List.of());
    }

    private MvcTestResult submit(String typeId, RequestPostProcessor as) {
        return submit(itServiceKey, typeId, as);
    }

    private MvcTestResult submit(String itService, String typeId, RequestPostProcessor as) {
        return post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", "メールが送れない", "details", "", "answers", Map.of()),
                as);
    }

    private static String key(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return read(result, "$.key");
    }

    private MvcTestResult link(String from, String kind, String to, RequestPostProcessor as) {
        return post(
                "/api/requests/" + from + "/links", Map.of("kind", kind, "target", to, "closeAsDuplicate", false), as);
    }

    private List<String> links(String request) {
        MvcTestResult result = get("/api/requests/" + request + "/links", agent);
        List<String> kinds = readAll(result, "$[*].kind");
        List<String> directions = readAll(result, "$[*].direction");
        List<String> keys = readAll(result, "$[*].key");
        return IntStream.range(0, keys.size())
                .mapToObj(i -> kinds.get(i) + " " + directions.get(i) + " " + keys.get(i))
                .toList();
    }

    private List<String> queue(String query) {
        MvcTestResult result = get("/api/queue?" + query, agent);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].key");
    }
}
