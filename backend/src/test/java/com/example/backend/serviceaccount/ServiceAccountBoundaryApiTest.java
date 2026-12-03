package com.example.backend.serviceaccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ServiceAccountBoundaryApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor osakaCustomer;
    private String projectKey = "";
    private String typeId = "";
    private String osaka = "";
    private String suffix = "";

    @BeforeEach
    void setUp() {
        suffix = String.valueOf(RUNS.incrementAndGet());
        admin = signedIn("sa.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("sa.agent" + suffix + "@example.com", "担当者", "AGENT");
        osakaCustomer = signedIn("sa.osaka" + suffix + "@example.com", "大阪のお客様", "CUSTOMER");
        projectKey = "SA" + suffix;
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "窓口", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        String site = read(post("/api/sites", Map.of("name", "大阪 " + suffix), admin), "$.id");
        osaka = read(post("/api/service-accounts", account("大阪 " + suffix, site), admin), "$.id");
        join(osaka, "sa.osaka" + suffix + "@example.com");
        leave(defaultServiceAccount().value().toString(), "sa.osaka" + suffix + "@example.com");
    }

    @Test
    void aRequestStaysInsideTheServiceAccountItWasMadeIn() {
        String key = submit(osakaCustomer);

        assertThat(get("/api/requests/" + key, osakaCustomer)).hasStatusOk();
        assertThat(get("/api/requests/" + key, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key + "/activity", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/requests/" + key + "/comments", comment(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(body(get("/api/queue?project=" + projectKey, agent))).doesNotContain(key);
        assertThat(get("/api/requests/" + key, admin)).hasStatusOk();

        join(osaka, "sa.agent" + suffix + "@example.com");
        assertThat(get("/api/requests/" + key, agent)).hasStatusOk();
        assertThat(body(get("/api/queue?project=" + projectKey, agent))).contains(key);
    }

    @Test
    void choosingOneServiceAccountNarrowsWhatIsShown() {
        String key = submit(osakaCustomer);
        join(osaka, "sa.agent" + suffix + "@example.com");
        MockHttpSession session = new MockHttpSession();

        assertThat(choose(session, defaultServiceAccount().value().toString()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.selected")
                .isEqualTo(defaultServiceAccount().value().toString());
        assertThat(mvc.get().uri("/api/requests/" + key).with(agent).session(session))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(choose(session, osaka)).hasStatusOk();
        assertThat(mvc.get().uri("/api/requests/" + key).with(agent).session(session))
                .hasStatusOk();

        assertThat(choose(session, null))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.selected")
                .isNull();
        assertThat(mvc.get().uri("/api/requests/" + key).with(agent).session(session))
                .hasStatusOk();
    }

    @Test
    void nobodyChoosesAServiceAccountTheyDoNotBelongTo() {
        MockHttpSession session = new MockHttpSession();

        assertThat(choose(session, osaka)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/service-accounts/mine", agent), "$.choices[*].id"))
                .containsExactly(defaultServiceAccount().value().toString());
        assertThat(readAll(get("/api/service-accounts/mine", admin), "$.choices[*].id"))
                .contains(osaka, defaultServiceAccount().value().toString());
    }

    @Test
    void aNewRecordGoesToTheChosenServiceAccountOrNeedsOne() {
        join(osaka, "sa.agent" + suffix + "@example.com");
        RequestPostProcessor twoAccounts = agent;

        assertThat(post("/api/projects/" + projectKey + "/requests", request(), twoAccounts))
                .hasStatus(HttpStatus.BAD_REQUEST);

        MvcTestResult created = mvc.post()
                .uri("/api/projects/" + projectKey + "/requests")
                .with(twoAccounts)
                .with(csrf())
                .header("X-Service-Account", osaka)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request()))
                .exchange();
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String key = read(created, "$.key");
        assertThat(get("/api/requests/" + key, osakaCustomer)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(serviceAccountOf(key)).isEqualTo(osaka);

        MvcTestResult outside = mvc.post()
                .uri("/api/projects/" + projectKey + "/requests")
                .with(osakaCustomer)
                .with(csrf())
                .header("X-Service-Account", defaultServiceAccount().value().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request()))
                .exchange();
        assertThat(outside).hasStatus(HttpStatus.CREATED);
        assertThat(serviceAccountOf(read(outside, "$.key"))).isEqualTo(osaka);
    }

    @Test
    void adminsManageServiceAccountsAndTheirPlaces() {
        String site = read(post("/api/sites", Map.of("name", "東京 " + suffix), admin), "$.id");
        String department = read(post("/api/departments", Map.of("name", "情報システム部 " + suffix), admin), "$.id");
        Map<String, @Nullable Object> placed = new HashMap<>();
        placed.put("name", "東京 情報システム " + suffix);
        placed.put("siteId", site);
        placed.put("departmentId", department);
        MvcTestResult created = post("/api/service-accounts", placed, admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.site.id").isEqualTo(site);
        String id = read(created, "$.id");

        placed.put("name", "別名 " + suffix);
        assertThat(post("/api/service-accounts", placed, admin))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("the site and department already have a service account");
        placed.put("name", "大阪 " + suffix);
        placed.put("siteId", null);
        assertThat(post("/api/service-accounts", placed, admin))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("the name is already used");
        assertThat(delete("/api/sites/" + site, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/service-accounts/" + defaultServiceAccount().value(), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);

        submit(osakaCustomer);
        assertThat(delete("/api/service-accounts/" + osaka, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/service-accounts/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/sites/" + site, admin)).hasStatus(HttpStatus.NO_CONTENT);

        for (String path : List.of("/api/service-accounts", "/api/sites", "/api/departments")) {
            assertThat(get(path, agent)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(post(path, Map.of("name", "x"), agent)).hasStatus(HttpStatus.FORBIDDEN);
        }
        assertThat(get("/api/service-accounts/" + osaka + "/members", agent)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void adminsChangeServiceAccountsAndEveryChangeIsRecorded() {
        String kyoto = "京都 " + suffix;
        String renamedSite = "京都府 " + suffix;
        String affairs = "総務部 " + suffix;
        String changed = "京都 総務 " + suffix;
        String site = read(post("/api/sites", Map.of("name", kyoto), admin), "$.id");
        String department = read(post("/api/departments", Map.of("name", affairs), admin), "$.id");
        String id = read(post("/api/service-accounts", account(kyoto, site), admin), "$.id");

        Map<String, @Nullable Object> placed = account(changed, site);
        placed.put("departmentId", department);
        MvcTestResult updated = put("/api/service-accounts/" + id, placed, admin);
        assertThat(updated).hasStatusOk();
        assertThat(read(updated, "$.name")).isEqualTo(changed);
        assertThat(read(updated, "$.department.id")).isEqualTo(department);
        assertThat(put("/api/service-accounts/" + id, placed, admin)).hasStatusOk();
        assertThat(read(put("/api/sites/" + site, Map.of("name", renamedSite), admin), "$.name"))
                .isEqualTo(renamedSite);
        assertThat(put("/api/sites/" + site, Map.of("name", renamedSite), admin))
                .hasStatusOk();
        String agentEmail = "sa.agent" + suffix + "@example.com";
        MvcTestResult added = post("/api/service-accounts/" + id + "/members", Map.of("email", agentEmail), admin);
        assertThat(read(added, "$.email")).isEqualTo(agentEmail);
        assertThat(readAll(get("/api/service-accounts/" + id + "/members", admin), "$[*].email"))
                .containsExactly(agentEmail);
        assertThat(post(
                        "/api/service-accounts/" + id + "/members",
                        Map.of("email", "nobody" + suffix + "@example.com"),
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/service-accounts/" + id + "/members", Map.of("email", "not-an-email"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete("/api/service-accounts/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/departments/" + department, admin)).hasStatus(HttpStatus.NO_CONTENT);

        String log = body(get("/api/audit-log?area=USERS", admin));
        assertThat(JsonPath.<List<String>>read(log, "$.entries[?(@.subject == '" + changed + "')].action"))
                .containsExactly("SERVICE_ACCOUNT_DELETED", "SERVICE_ACCOUNT_MEMBER_ADDED", "SERVICE_ACCOUNT_CHANGED");
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        log,
                        "$.entries[?(@.subject == '" + changed
                                + "' && @.action == 'SERVICE_ACCOUNT_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of("field", "name", "before", kyoto, "after", changed),
                        Map.of("field", "department", "before", "", "after", affairs));
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        log, "$.entries[?(@.subject == '" + affairs + "')].changes[*]"))
                .containsExactly(
                        Map.of("field", "name", "before", affairs, "after", ""),
                        Map.of("field", "name", "before", "", "after", affairs));
        assertThat(JsonPath.<List<Map<String, String>>>read(
                        log, "$.entries[?(@.subject == '" + renamedSite + "')].changes[*]"))
                .containsExactly(Map.of("field", "name", "before", kyoto, "after", renamedSite));
    }

    @Test
    void signedOutVisitorsHaveNoServiceAccounts() {
        assertThat(get("/api/service-accounts/mine", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(put("/api/service-accounts/selection", Map.of(), anonymous()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult choose(MockHttpSession session, @Nullable String serviceAccount) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("serviceAccountId", serviceAccount);
        return mvc.put()
                .uri("/api/service-accounts/selection")
                .with(agent)
                .with(csrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    private void join(String serviceAccount, String email) {
        assertThat(post("/api/service-accounts/" + serviceAccount + "/members", Map.of("email", email), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private void leave(String serviceAccount, String email) {
        assertThat(delete("/api/service-accounts/" + serviceAccount + "/members/" + idOf(email), admin))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    private String submit(RequestPostProcessor as) {
        MvcTestResult created = post("/api/projects/" + projectKey + "/requests", request(), as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private Map<String, Object> request() {
        return Map.of("requestTypeId", typeId, "summary", "大阪の依頼", "details", "", "answers", Map.of());
    }

    private static Map<String, Object> comment() {
        return Map.of("body", "見えないはず", "internal", false, "attachmentIds", List.of());
    }

    private static Map<String, @Nullable Object> account(String name, String site) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("name", name);
        body.put("siteId", site);
        body.put("departmentId", null);
        return body;
    }
}
