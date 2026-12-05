package com.example.backend.platform.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.transaction.annotation.Transactional;

@Transactional
class SupportDeskSeparationApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agentA;
    private RequestPostProcessor agentB;
    private RequestPostProcessor customerA;
    private RequestPostProcessor customerB;
    private RequestPostProcessor customerC;
    private int run;
    private String deskA = "";
    private String deskB = "";
    private String organizationA = "";
    private String organizationB = "";
    private String organizationC = "";
    private String assetType = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet();
        admin = signedIn("separation.admin@example.com", "管理者", "ADMIN");
        agentA = signedIn("separation.agent-a@example.com", "A の担当者", "AGENT");
        agentB = signedIn("separation.agent-b@example.com", "B の担当者", "AGENT");
        customerA = signedIn(customer("a"), "顧客 A の人", "CUSTOMER");
        customerB = signedIn(customer("b"), "顧客 B の人", "CUSTOMER");
        customerC = signedIn(customer("c"), "顧客 C の人", "CUSTOMER");
        jdbc.sql("UPDATE support_desks SET agent_access = 'LISTED'").update();

        organizationA = organization("顧客 A " + run, customer("a"));
        organizationB = organization("顧客 B " + run, customer("b"));
        organizationC = organization("顧客 C " + run, customer("c"));
        deskA = supportDesk("HA" + run, "separation.agent-a@example.com", organizationA, organizationB);
        deskB = supportDesk("HB" + run, "separation.agent-b@example.com", organizationB, organizationC);
        assetType = read(post("/api/asset-types", Map.of("name", "端末 " + run, "attributes", List.of()), admin), "$.id");
    }

    @Test
    void eachCustomerSeesOnlyTheSupportDesksTheyContract() {
        assertThat(supportDesks(customerA)).contains(deskA).doesNotContain(deskB);
        assertThat(supportDesks(customerB)).contains(deskA, deskB);
        assertThat(supportDesks(customerC)).contains(deskB).doesNotContain(deskA);
    }

    @Test
    void eachSupportDeskSeesOnlyTheRequestsOfItsCustomers() {
        String fromA = submit(deskA, customerA);
        String fromBToA = submit(deskA, customerB);
        String fromBToB = submit(deskB, customerB);
        String fromC = submit(deskB, customerC);

        for (String visible : List.of(fromA, fromBToA)) {
            assertThat(get("/api/requests/" + visible, agentA)).hasStatusOk();
            assertThat(get("/api/requests/" + visible, agentB)).hasStatus(HttpStatus.NOT_FOUND);
        }
        for (String visible : List.of(fromBToB, fromC)) {
            assertThat(get("/api/requests/" + visible, agentB)).hasStatusOk();
            assertThat(get("/api/requests/" + visible, agentA)).hasStatus(HttpStatus.NOT_FOUND);
        }
    }

    @Test
    void agentsListOnlyTheOrganizationsTheirSupportDesksServe() {
        assertThat(readAll(get("/api/organizations", agentA), "$[*].id"))
                .contains(organizationA, organizationB)
                .doesNotContain(organizationC);
        assertThat(readAll(get("/api/organizations", agentB), "$[*].id"))
                .contains(organizationB, organizationC)
                .doesNotContain(organizationA);
        assertThat(readAll(get("/api/organizations", admin), "$[*].id"))
                .contains(organizationA, organizationB, organizationC);
        assertThat(get("/api/organizations", customerA)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void anAgentServingAnOpenSupportDeskSeesEveryOrganization() {
        assertThat(put("/api/support-desks/" + deskA + "/portal-access", Map.of("access", "EVERYONE"), admin))
                .hasStatusOk();

        assertThat(readAll(get("/api/organizations", agentA), "$[*].id"))
                .contains(organizationA, organizationB, organizationC);
        assertThat(customers(agentA)).contains(customer("a"), customer("b"), customer("c"));
    }

    @Test
    void agentsFindOnlyTheCustomersTheirSupportDesksServe() {
        assertThat(customers(agentA)).containsExactlyInAnyOrder(customer("a"), customer("b"));
        assertThat(customers(agentB)).containsExactlyInAnyOrder(customer("b"), customer("c"));
        assertThat(customers(admin)).containsExactlyInAnyOrder(customer("a"), customer("b"), customer("c"));
    }

    @Test
    void aCompanyContractServesEveryOrganizationOfTheCompany() {
        String company = read(post("/api/customer-companies", Map.of("name", "顧客企業 " + run), admin), "$.id");
        RequestPostProcessor headCustomer = signedIn(customer("head"), "本社の人", "CUSTOMER");
        RequestPostProcessor branchCustomer = signedIn(customer("branch"), "支店の人", "CUSTOMER");
        String head = organization("本社 " + run, company, customer("head"));
        String branch = organization("支店 " + run, company, customer("branch"));
        assertThat(supportDesks(branchCustomer)).doesNotContain(deskA);

        contract(service(deskA), Map.of("companyId", company), "2000-01-01", null);

        assertThat(supportDesks(headCustomer)).contains(deskA);
        assertThat(supportDesks(branchCustomer)).contains(deskA);
        submit(deskA, branchCustomer);
        assertThat(customers(agentA)).contains(customer("head"), customer("branch"));
        assertThat(readAll(get("/api/organizations", agentA), "$[*].id")).contains(head, branch);
        assertThat(customers(agentB)).doesNotContain(customer("head"), customer("branch"));
    }

    @Test
    void onlyAContractInItsPeriodServesTheCustomer() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        String service = service(deskA);
        RequestPostProcessor endedCustomer = signedIn(customer("ended"), "終了した人", "CUSTOMER");
        RequestPostProcessor futureCustomer = signedIn(customer("future"), "開始前の人", "CUSTOMER");
        String ended = organization("終了 " + run, customer("ended"));
        String future = organization("開始前 " + run, customer("future"));
        contract(
                service,
                Map.of("organizationId", ended),
                "2000-01-01",
                today.minusDays(1).toString());
        contract(service, Map.of("organizationId", future), today.plusDays(1).toString(), null);

        assertThat(supportDesks(endedCustomer)).doesNotContain(deskA);
        assertThat(supportDesks(futureCustomer)).doesNotContain(deskA);
        assertThat(customers(agentA)).doesNotContain(customer("ended"), customer("future"));

        contract(service, Map.of("organizationId", ended), "2000-01-01", today.toString());
        assertThat(supportDesks(endedCustomer)).contains(deskA);
    }

    @Test
    void aContractForAServiceOfAnotherSupportDeskDoesNotServe() {
        RequestPostProcessor elsewhereCustomer = signedIn(customer("elsewhere"), "別のサポート窓口の人", "CUSTOMER");
        String elsewhere = organization("別のサポート窓口 " + run, customer("elsewhere"));
        String unhandled = read(
                post("/api/services", Map.of("name", "未担当 " + run, "description", "", "tier", "TIER_3"), admin),
                "$.id");
        contract(unhandled, Map.of("organizationId", elsewhere), "2000-01-01", null);
        contract(service(deskB), Map.of("organizationId", elsewhere), "2000-01-01", null);

        assertThat(supportDesks(elsewhereCustomer)).contains(deskB).doesNotContain(deskA);
    }

    @Test
    void agentsSeeOnlyTheAssetsOfCustomersTheyServe() {
        String server = asset("共用サーバー", null);
        String ownedByA = asset("A の端末", customer("a"));
        String ownedByC = asset("C の端末", customer("c"));
        String ownedByStaff = asset("担当者の端末", "separation.agent-b@example.com");

        assertThat(readAll(get("/api/assets?q=" + token(), agentA), "$[*].id"))
                .containsExactlyInAnyOrder(server, ownedByA, ownedByStaff);
        assertThat(readAll(get("/api/assets?q=" + token(), agentB), "$[*].id"))
                .containsExactlyInAnyOrder(server, ownedByC, ownedByStaff);
        assertThat(readAll(get("/api/assets?q=" + token(), admin), "$[*].id"))
                .containsExactlyInAnyOrder(server, ownedByA, ownedByC, ownedByStaff);

        assertThat(get("/api/assets/" + ownedByA, agentA)).hasStatusOk();
        for (String hidden : List.of(
                "/api/assets/" + ownedByC,
                "/api/assets/" + ownedByC + "/relations",
                "/api/assets/" + ownedByC + "/impact",
                "/api/assets/" + ownedByC + "/services",
                "/api/assets/" + ownedByC + "/requests")) {
            assertThat(get(hidden, agentA)).hasStatus(HttpStatus.NOT_FOUND);
        }
        assertThat(put("/api/assets/" + ownedByC, assetBody("書き換え", null), agentA))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/assets/" + ownedByC, agentA)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/assets/" + ownedByC, admin)).hasStatusOk();
    }

    @Test
    void agentsCannotGiveAnAssetToACustomerTheyDoNotServe() {
        assertThat(post("/api/assets", assetBody("C の新しい端末 " + run, customer("c")), agentA))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String mine = asset("A の新しい端末", customer("a"));
        assertThat(put("/api/assets/" + mine, assetBody("A の新しい端末 " + run, customer("c")), agentA))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/assets/" + mine, assetBody("B の端末 " + run, customer("b")), agentA))
                .hasStatusOk();
        assertThat(delete("/api/assets/" + mine, agentA)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/assets/" + mine, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void relationsAndImpactLeaveOutAssetsOfOtherCustomers() {
        String server = asset("共用サーバー", null);
        String ownedByA = asset("A の端末", customer("a"));
        String ownedByC = asset("C の端末", customer("c"));
        relate(ownedByA, server);
        relate(ownedByC, server);

        assertThat(readAll(get("/api/assets/" + server + "/relations", agentA), "$[*].from.id"))
                .containsExactly(ownedByA);
        assertThat(readAll(get("/api/assets/" + server + "/relations", admin), "$[*].from.id"))
                .containsExactlyInAnyOrder(ownedByA, ownedByC);
        assertThat(readAll(get("/api/assets/" + server + "/impact", agentA), "$.assets[*].id"))
                .containsExactly(ownedByA);
        assertThat(readAll(get("/api/assets/" + server + "/impact", agentB), "$.assets[*].id"))
                .containsExactly(ownedByC);

        String hiddenRelation = readAll(
                        get("/api/assets/" + server + "/relations", admin),
                        "$[?(@.from.id == '%s')].id".formatted(ownedByC))
                .getFirst();
        assertThat(delete("/api/assets/" + server + "/relations/" + hiddenRelation, agentA))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post(
                        "/api/assets/" + server + "/relations",
                        Map.of("targetId", ownedByC, "kind", "DEPENDS_ON"),
                        agentA))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String shownRelation = read(get("/api/assets/" + server + "/relations", agentA), "$[0].id");
        assertThat(delete("/api/assets/" + server + "/relations/" + shownRelation, agentA))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/assets/" + server + "/relations", admin), "$[*].from.id"))
                .containsExactly(ownedByC);
    }

    @Test
    void linkingAssetsKeepsTheOnesTheAgentCannotSee() {
        String ownedByA = asset("A の端末", customer("a"));
        String ownedByB = asset("B の端末", customer("b"));
        String ownedByC = asset("C の端末", customer("c"));
        String service = read(
                post("/api/services", Map.of("name", "メール " + run, "description", "", "tier", "TIER_2"), admin),
                "$.id");
        assertThat(put("/api/services/" + service + "/assets", Map.of("assetIds", List.of(ownedByA, ownedByC)), admin))
                .hasStatusOk();

        assertThat(readAll(get("/api/services/" + service + "/assets", agentA), "$[*].id"))
                .containsExactly(ownedByA);
        assertThat(put("/api/services/" + service + "/assets", Map.of("assetIds", List.of(ownedByC)), agentA))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(
                        put("/api/services/" + service + "/assets", Map.of("assetIds", List.of(ownedByB)), agentA),
                        "$[*].id"))
                .containsExactly(ownedByB);
        assertThat(readAll(get("/api/services/" + service + "/assets", admin), "$[*].id"))
                .containsExactlyInAnyOrder(ownedByB, ownedByC);
        assertThat(readAll(get("/api/assets/" + ownedByB + "/services", agentA), "$[*].id"))
                .containsExactly(service);

        String request = submit(deskA, customerB);
        String assets = "/api/requests/" + request + "/assets";
        assertThat(put(assets, Map.of("assetIds", List.of(ownedByA, ownedByC)), admin))
                .hasStatusOk();
        assertThat(readAll(get(assets, agentA), "$[*].id")).containsExactly(ownedByA);
        assertThat(put(assets, Map.of("assetIds", List.of(ownedByC)), agentA)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(put(assets, Map.of("assetIds", List.of(ownedByB)), agentA), "$[*].id"))
                .containsExactly(ownedByB);
        assertThat(readAll(get(assets, admin), "$[*].id")).containsExactlyInAnyOrder(ownedByB, ownedByC);
        assertThat(readAll(get("/api/assets/" + ownedByB + "/requests", agentA), "$[*].key"))
                .containsExactly(request);
    }

    private String token() {
        return "sep" + run + "x";
    }

    private String customer(String name) {
        return "separation" + run + "." + name + "@example.com";
    }

    private String organization(String name, String member) {
        return join(read(post("/api/organizations", Map.of("name", name), admin), "$.id"), member);
    }

    private String organization(String name, String company, String member) {
        return join(
                read(post("/api/organizations", Map.of("name", name, "companyId", company), admin), "$.id"), member);
    }

    private String join(String id, String member) {
        assertThat(post("/api/organizations/" + id + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
        return id;
    }

    private String supportDesk(String key, String agent, String... organizations) {
        assertThat(post("/api/support-desks", Map.of("key", key, "name", "サポート窓口 " + key, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        "/api/support-desks/" + key + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        openPortalOnlyTo(key, List.of(), List.of(organizations), admin);
        assertThat(put(
                        "/api/support-desks/" + key + "/agents",
                        Map.of("access", "LISTED", "agentIds", List.of(idOf(agent))),
                        admin))
                .hasStatusOk();
        return key;
    }

    private String service(String desk) {
        return read(
                post(
                        "/api/services",
                        Map.of(
                                "name",
                                "サポート窓口 " + desk + " " + System.nanoTime(),
                                "description",
                                "",
                                "tier",
                                "TIER_3",
                                "supportDesk",
                                desk),
                        admin),
                "$.id");
    }

    private void contract(String service, Map<String, String> party, String startsOn, @Nullable String endsOn) {
        Map<String, @Nullable Object> body = new HashMap<>(party);
        body.put("serviceId", service);
        body.put("startsOn", startsOn);
        body.put("endsOn", endsOn);
        assertThat(post("/api/contracts", body, admin)).hasStatus(HttpStatus.CREATED);
    }

    private List<String> supportDesks(RequestPostProcessor as) {
        return readAll(get("/api/support-desks", as), "$[*].key");
    }

    private List<String> customers(RequestPostProcessor as) {
        return readAll(get("/api/customers?text=separation" + run + ".", as), "$[*].email");
    }

    private String submit(String desk, RequestPostProcessor as) {
        String type = read(get("/api/support-desks/" + desk + "/request-types", as), "$[0].id");
        MvcTestResult created = post(
                "/api/support-desks/" + desk + "/requests",
                Map.of("requestTypeId", type, "summary", "PC が動かない", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String asset(String name, @Nullable String owner) {
        MvcTestResult created = post("/api/assets", assetBody(name + " " + token(), owner), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private Map<String, @Nullable Object> assetBody(String name, @Nullable String owner) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("typeId", assetType);
        body.put("name", name);
        body.put("owner", owner);
        body.put("attributes", Map.of());
        return body;
    }

    private void relate(String from, String to) {
        assertThat(post("/api/assets/" + from + "/relations", Map.of("targetId", to, "kind", "DEPENDS_ON"), admin))
                .hasStatus(HttpStatus.CREATED);
    }
}
