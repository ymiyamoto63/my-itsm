package com.example.backend.servicedesk.onbehalf;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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
    private String itService = "";
    private String typeId = "";
    private String fieldId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("behalf.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("behalf.agent@example.com", "担当者", "AGENT");
        alice = signedIn("behalf.alice@example.com", "代理 アリス", "CUSTOMER");
        signedIn("behalf.bob@example.com", "代理 ボブ", "CUSTOMER");
        itService = "OB" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "代理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/services/" + itService + "/request-types",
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
    @Requirement(id = "R69-0-56", value = "エージェントは電話や対面で受けた依頼を、お客様を報告者として代わりに出せ、その依頼はお客様の依頼として並ぶ")
    void anAgentRaisesARequestForACustomerWhoThenOwnsIt() {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests/on-behalf",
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
    @Requirement(id = "R69-0-392", value = "代理で起票した依頼では、依頼者に受付のメールが届く")
    void theCustomerIsToldThatTheRequestRaisedForThemArrived() {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests/on-behalf",
                Map.of(
                        "customerId",
                        idOf("behalf.alice@example.com"),
                        "requestTypeId",
                        typeId,
                        "summary",
                        "電話で頼まれたプリンターの設定",
                        "details",
                        "",
                        "answers",
                        Map.of(fieldId, "5678")),
                agent);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String key = read(created, "$.key");

        assertThat(mailpit.receivedBy("behalf.alice@example.com"))
                .extracting(ReceivedMail::subject)
                .contains("[" + key + "] 依頼を受け付けました: 電話で頼まれたプリンターの設定");
        assertThat(mailpit.receivedBy("behalf.agent@example.com"))
                .extracting(ReceivedMail::subject)
                .noneMatch(subject -> subject.startsWith("[" + key + "] 依頼を受け付けました"));
    }

    @Test
    @Requirement(id = "R69-0-393", value = "代理の起票で依頼者を探すと、結果は 20 件まで")
    void aSearchForTheCustomerShowsAtMostTwentyPeople() {
        String name = "依頼者探し" + RUNS.incrementAndGet();
        addCustomers(name, 1, 20);
        assertThat(readAll(get("/api/customers?text=" + name, admin), "$[*].email"))
                .hasSize(20);

        addCustomers(name, 21, 21);
        List<String> found = readAll(get("/api/customers?text=" + name, admin), "$[*].displayName");
        assertThat(found).hasSize(20).doesNotContain(name + " 21");
    }

    @Test
    @Requirement(id = "R69-0-57", value = "エージェントは名前かメールアドレスで有効なお客様を探せ、止めたお客様とスタッフは出ない")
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
    @Requirement(id = "R69-0-57")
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
    @Requirement(id = "R69-0-58", value = "代わりに依頼を出せるのはスタッフだけで、報告者にできるのは有効なお客様だけ")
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
        assertThat(post("/api/services/" + itService + "/requests/on-behalf", forAgent, agent))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("a request can be raised only for an active customer");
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
        assertThat(post("/api/services/" + itService + "/requests/on-behalf", forNobody, agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services/" + itService + "/requests/on-behalf", forAgent, alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/customers?text=代理", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    private void addCustomers(String name, int from, int to) {
        jdbc.sql("""
                        INSERT INTO users (email, display_name, role)
                        SELECT :prefix || n || '@example.com', :name || ' ' || lpad(n::text, 2, '0'), 'CUSTOMER'
                        FROM generate_series(:from, :to) AS n
                        """)
                .param("prefix", "behalf.search." + name.hashCode() + ".")
                .param("name", name)
                .param("from", from)
                .param("to", to)
                .update();
    }
}
