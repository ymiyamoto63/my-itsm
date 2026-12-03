package com.example.backend.onbehalf;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class BehalfRequestApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String project = "";
    private String typeId = "";
    private String fieldId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("behalf.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("behalf.agent@example.com", "担当者", "AGENT");
        alice = signedIn("behalf.alice@example.com", "代理 アリス", "CUSTOMER");
        signedIn("behalf.bob@example.com", "代理 ボブ", "CUSTOMER");
        project = "OB" + RUNS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", project, "name", "代理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/projects/" + project + "/request-types",
                Map.of(
                        "name",
                        "電話の受付",
                        "description",
                        "",
                        "workCategory",
                        "SERVICE_REQUEST",
                        "fields",
                        List.of(Map.of("label", "内線番号", "kind", "SHORT_TEXT", "required", true, "options", List.of()))),
                admin);
        typeId = read(type, "$.id");
        fieldId = read(type, "$.fields[0].id");
    }

    @Test
    void anAgentRaisesARequestForACustomerWhoThenOwnsIt() {
        MvcTestResult created = post(
                "/api/projects/" + project + "/requests/on-behalf",
                Map.of(
                        "customerId",
                        idOf("behalf.alice@example.com"),
                        "requestTypeId",
                        typeId,
                        "summary",
                        "電話でパスワードの再設定を頼まれた",
                        "details",
                        "",
                        "answers",
                        Map.of(fieldId, "1234")),
                agent);

        assertThat(created).hasStatus(HttpStatus.CREATED);
        String key = read(created, "$.key");
        assertThat(created.getResponse().getHeader("Location")).isEqualTo("/api/requests/" + key);
        MvcTestResult mine = get("/api/requests/mine", alice);
        assertThat(mine).bodyJson().extractingPath("$[0].key").isEqualTo(key);
        assertThat(mine).bodyJson().extractingPath("$[0].reporter.displayName").isEqualTo("代理 アリス");
    }

    @Test
    void aRequestRaisedByAnAgentOfSeveralServiceAccountsGoesToTheCustomersOwn() {
        String site = read(post("/api/sites", Map.of("name", "代理の拠点 " + project), admin), "$.id");
        Map<String, @Nullable Object> account = new HashMap<>();
        account.put("name", "代理の拠点 " + project);
        account.put("siteId", site);
        account.put("departmentId", null);
        String branch = read(post("/api/service-accounts", account, admin), "$.id");
        for (String email : List.of("behalf.agent@example.com", "behalf.alice@example.com")) {
            assertThat(post("/api/service-accounts/" + branch + "/members", Map.of("email", email), admin))
                    .hasStatus(HttpStatus.CREATED);
        }
        assertThat(delete(
                        "/api/service-accounts/" + defaultServiceAccount().value() + "/members/"
                                + idOf("behalf.alice@example.com"),
                        admin))
                .hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult created = post(
                "/api/projects/" + project + "/requests/on-behalf",
                Map.of(
                        "customerId",
                        idOf("behalf.alice@example.com"),
                        "requestTypeId",
                        typeId,
                        "summary",
                        "拠点のお客様の依頼",
                        "details",
                        "",
                        "answers",
                        Map.of(fieldId, "1234")),
                agent);

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(get("/api/requests/" + read(created, "$.key"), alice)).hasStatusOk();
    }

    @Test
    void agentsFindActiveCustomersByNameOrEmail() {
        MvcTestResult found = get("/api/customers?text=代理", agent);

        assertThat(found).hasStatusOk();
        assertThat(found).bodyJson().extractingPath("$[*].displayName").isEqualTo(List.of("代理 アリス", "代理 ボブ"));
        assertThat(found).bodyJson().extractingPath("$[0].email").isEqualTo("behalf.alice@example.com");
        assertThat(get("/api/customers?text=behalf.agent", agent))
                .bodyJson()
                .extractingPath("$")
                .isEqualTo(List.of());

        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = 'behalf.bob@example.com'")
                .update();
        assertThat(get("/api/customers?text=代理", agent))
                .bodyJson()
                .extractingPath("$[*].displayName")
                .isEqualTo(List.of("代理 アリス"));
    }

    @Test
    void deactivatedCustomersDoNotCrowdOutActiveOnes() {
        jdbc.sql("""
                        INSERT INTO users (email, display_name, role, deactivated_at)
                        SELECT 'behalf.gone' || n || '@example.com', '代理 あ' || n, 'CUSTOMER', now()
                        FROM generate_series(1, 25) AS n
                        ON CONFLICT DO NOTHING
                        """).update();

        assertThat(get("/api/customers?text=代理", agent))
                .bodyJson()
                .extractingPath("$[0].displayName")
                .isEqualTo("代理 アリス");
    }

    @Test
    void onlyStaffRaiseRequestsAndOnlyForActiveCustomers() {
        Map<String, Object> forAgent = Map.of(
                "customerId",
                idOf("behalf.agent@example.com"),
                "requestTypeId",
                typeId,
                "summary",
                "代わりに",
                "details",
                "",
                "answers",
                Map.of(fieldId, "1"));
        assertThat(post("/api/projects/" + project + "/requests/on-behalf", forAgent, agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        Map<String, Object> forNobody = Map.of(
                "customerId",
                UUID.randomUUID().toString(),
                "requestTypeId",
                typeId,
                "summary",
                "代わりに",
                "details",
                "",
                "answers",
                Map.of(fieldId, "1"));
        assertThat(post("/api/projects/" + project + "/requests/on-behalf", forNobody, agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/projects/" + project + "/requests/on-behalf", forAgent, alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/customers?text=代理", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }
}
