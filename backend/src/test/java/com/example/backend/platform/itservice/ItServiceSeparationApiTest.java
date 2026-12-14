package com.example.backend.platform.itservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.configuration.asset.application.ImpactAnalysis;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.transaction.annotation.Transactional;

@Transactional
class ItServiceSeparationApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agentA;
    private RequestPostProcessor agentB;
    private RequestPostProcessor customerA;
    private RequestPostProcessor customerB;
    private static final String MISSING = "00000000-0000-0000-0000-000000000000";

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
        jdbc.sql(
                        "DELETE FROM department_members WHERE user_id IN (SELECT id FROM users WHERE email LIKE 'separation.agent-%')")
                .update();

        organizationA = organization("顧客 A " + run, customer("a"));
        organizationB = organization("顧客 B " + run, customer("b"));
        organizationC = organization("顧客 C " + run, customer("c"));
        deskA = itService("HA" + run, "separation.agent-a@example.com", organizationA, organizationB);
        deskB = itService("HB" + run, "separation.agent-b@example.com", organizationB, organizationC);
        assetType = read(post("/api/asset-types", Map.of("name", "端末 " + run, "attributes", List.of()), admin), "$.id");
    }

    @Test
    void eachCustomerSeesOnlyTheItServicesTheyContract() {
        assertThat(itServices(customerA)).contains(deskA).doesNotContain(deskB);
        assertThat(itServices(customerB)).contains(deskA, deskB);
        assertThat(itServices(customerC)).contains(deskB).doesNotContain(deskA);
    }

    @Test
    void eachItServiceSeesOnlyTheRequestsOfItsCustomers() {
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
    @Requirement(id = "R69-0-190", value = "エージェントが見て選べる組織とお客様は担当するサービスを使える相手だけで、誰にでも開いたサービスを担当するとすべてになる")
    void agentsListOnlyTheOrganizationsTheirItServicesServe() {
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
    @Requirement(id = "R69-0-190")
    void anAgentServingAnOpenItServiceSeesEveryOrganization() {
        openToEveryone(deskA);

        assertThat(readAll(get("/api/organizations", agentA), "$[*].id"))
                .contains(organizationA, organizationB, organizationC);
        assertThat(customers(agentA)).contains(customer("a"), customer("b"), customer("c"));
    }

    @Test
    @Requirement(id = "R69-0-190")
    void agentsFindOnlyTheCustomersTheirItServicesServe() {
        assertThat(customers(agentA)).containsExactlyInAnyOrder(customer("a"), customer("b"));
        assertThat(customers(agentB)).containsExactlyInAnyOrder(customer("b"), customer("c"));
        assertThat(customers(admin)).containsExactlyInAnyOrder(customer("a"), customer("b"), customer("c"));
    }

    @Test
    void aCompanyContractServesEveryOrganizationOfTheCompany() {
        String company = read(post("/api/customer-companies", Map.of("name", "分離の顧客企業 " + run), admin), "$.id");
        RequestPostProcessor headCustomer = signedIn(customer("head"), "本社の人", "CUSTOMER");
        RequestPostProcessor branchCustomer = signedIn(customer("branch"), "支店の人", "CUSTOMER");
        String head = organization("本社 " + run, company, customer("head"));
        String branch = organization("支店 " + run, company, customer("branch"));
        assertThat(itServices(branchCustomer)).doesNotContain(deskA);

        contract(service(deskA), Map.of("companyId", company), "2000-01-01", null);

        assertThat(itServices(headCustomer)).contains(deskA);
        assertThat(itServices(branchCustomer)).contains(deskA);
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

        assertThat(itServices(endedCustomer)).doesNotContain(deskA);
        assertThat(itServices(futureCustomer)).doesNotContain(deskA);
        assertThat(customers(agentA)).doesNotContain(customer("ended"), customer("future"));

        contract(service, Map.of("organizationId", ended), "2000-01-01", today.toString());
        assertThat(itServices(endedCustomer)).contains(deskA);
    }

    @Test
    void aContractForAServiceOfAnotherItServiceDoesNotServe() {
        RequestPostProcessor elsewhereCustomer = signedIn(customer("elsewhere"), "別のサービスの人", "CUSTOMER");
        String elsewhere = organization("別のサービス " + run, customer("elsewhere"));
        String unhandled = createService("未担当 " + run, "TIER_3", admin);
        contract(unhandled, Map.of("organizationId", elsewhere), "2000-01-01", null);
        contract(service(deskB), Map.of("organizationId", elsewhere), "2000-01-01", null);

        assertThat(itServices(elsewhereCustomer)).contains(deskB).doesNotContain(deskA);
    }

    @Test
    @Requirement(id = "R69-0-382", value = "エージェントは担当するサービスを使う顧客の資産だけを見られ、担当しない顧客には資産を渡せない")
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
    @Requirement(id = "R69-0-382")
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
    @Requirement(id = "R69-0-382")
    void agentsSeeOnlyTheAssetsOfCustomerCompaniesAndOrganizationsTheyServe() {
        String company = read(post("/api/customer-companies", Map.of("name", "資産の企業 " + run), admin), "$.id");
        signedIn(customer("asset-head"), "資産の本社の人", "CUSTOMER");
        String head = organization("資産の本社 " + run, company, customer("asset-head"));
        contract(service(deskA), Map.of("organizationId", head), "2000-01-01", null);
        assertThat(readAll(get("/api/customer-scopes", agentA), "$[*].id"))
                .contains(company, head, organizationA)
                .doesNotContain(organizationC);
        assertThat(readAll(get("/api/customer-scopes", agentB), "$[*].id"))
                .contains(organizationC)
                .doesNotContain(company, head, organizationA);
        assertThat(get("/api/customer-scopes", customerA)).hasStatus(HttpStatus.FORBIDDEN);
        String ofA = customerAsset("A の機器", "ORGANIZATION", organizationA, admin);
        String ofC = customerAsset("C の機器", "ORGANIZATION", organizationC, admin);
        String ofCompany = customerAsset("企業の機器", "COMPANY", company, admin);

        assertThat(readAll(get("/api/assets?q=" + token(), agentA), "$[*].id"))
                .contains(ofA, ofCompany)
                .doesNotContain(ofC);
        assertThat(readAll(get("/api/assets?q=" + token(), agentB), "$[*].id"))
                .contains(ofC)
                .doesNotContain(ofA, ofCompany);
        assertThat(get("/api/assets/" + ofCompany, agentA))
                .bodyJson()
                .extractingPath("$.customer.name")
                .isEqualTo("資産の企業 " + run);
        assertThat(get("/api/assets/" + ofC, agentA)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/assets/" + ofCompany, agentB)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(post("/api/assets", customerAssetBody("C の新しい機器", "ORGANIZATION", organizationC), agentA))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/assets", customerAssetBody("企業の新しい機器", "COMPANY", company), agentB))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/assets", customerAssetBody("企業の新しい機器", "COMPANY", company), agentA))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/assets", customerAssetBody("無い組織の機器", "ORGANIZATION", MISSING), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-381", value = "お客様は自分の顧客企業・組織・自分の資産を見られ、依頼を出すときに選べる")
    void customersSeeTheAssetsOfTheirCompaniesOrganizationsAndOwnAndPickThemInARequest() {
        String company = read(post("/api/customer-companies", Map.of("name", "お客様の資産の企業 " + run), admin), "$.id");
        organization("お客様の資産の本社 " + run, company, customer("a"));
        String ofA = customerAsset("A の機器", "ORGANIZATION", organizationA, admin);
        String ofC = customerAsset("C の機器", "ORGANIZATION", organizationC, admin);
        String ofCompany = customerAsset("企業の機器", "COMPANY", company, admin);
        String usedByA = asset("A の人の PC", customer("a"));
        String ownAsset = asset("自社のサーバー", null);

        assertThat(readAll(get("/api/assets/mine", customerA), "$[*].id"))
                .contains(ofA, ofCompany, usedByA)
                .doesNotContain(ofC, ownAsset);
        assertThat(readAll(get("/api/assets/mine", customerC), "$[*].id"))
                .contains(ofC)
                .doesNotContain(ofA, ofCompany, usedByA);
        assertThat(get("/api/assets/mine", customerA))
                .bodyJson()
                .extractingPath("$[?(@.id == '" + usedByA + "')].userName")
                .isEqualTo(List.of("顧客 A の人"));

        assertThat(submitWithAssets(deskA, customerA, List.of(ofC))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submitWithAssets(deskA, customerA, List.of(ownAsset))).hasStatus(HttpStatus.BAD_REQUEST);
        MvcTestResult submitted = submitWithAssets(deskA, customerA, List.of(ofA, ofCompany));
        assertThat(submitted).hasStatus(HttpStatus.CREATED);
        String key = read(submitted, "$.key");
        assertThat(readAll(get("/api/requests/" + key + "/assets", customerA), "$[*].id"))
                .containsExactlyInAnyOrder(ofA, ofCompany);
        assertThat(put(
                        "/api/requests/" + key + "/assets",
                        Map.of("assetIds", List.of(ofA, ofCompany, ownAsset)),
                        admin))
                .hasStatusOk();

        assertThat(readAll(get("/api/requests/" + key + "/assets", customerA), "$[*].id"))
                .containsExactlyInAnyOrder(ofA, ofCompany);
        assertThat(readAll(get("/api/requests/" + key + "/assets", agentA), "$[*].id"))
                .containsExactlyInAnyOrder(ofA, ownAsset);
        assertThat(readAll(get("/api/requests/" + key + "/assets", admin), "$[*].id"))
                .containsExactlyInAnyOrder(ofA, ofCompany, ownAsset);
        assertThat(get("/api/requests/" + key + "/assets", customerC)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/requests/" + key + "/assets", Map.of("assetIds", List.of(ofA)), customerA))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-383", value = "顧客の資産を使う人は、その顧客に属する人に限る")
    void theUserOfACustomerAssetBelongsToTheCustomer() {
        Map<String, @Nullable Object> usedByA = customerAssetBody("A の人の端末", "ORGANIZATION", organizationA);
        usedByA.put("owner", customer("a"));
        assertThat(post("/api/assets", usedByA, admin)).hasStatus(HttpStatus.CREATED);
        Map<String, @Nullable Object> usedByC = customerAssetBody("C の人の端末", "ORGANIZATION", organizationA);
        usedByC.put("owner", customer("c"));
        assertThat(post("/api/assets", usedByC, admin)).hasStatus(HttpStatus.BAD_REQUEST);

        Map<String, @Nullable Object> keptBody = customerAssetBody("A の人が残した端末", "ORGANIZATION", organizationA);
        keptBody.put("owner", customer("a"));
        String kept = read(post("/api/assets", keptBody, admin), "$.id");
        String customerAId = jdbc.sql("SELECT id::text FROM users WHERE email = :email")
                .param("email", customer("a"))
                .query(String.class)
                .single();
        assertThat(delete("/api/organizations/" + organizationA + "/members/" + customerAId, admin))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put("/api/assets/" + kept, keptBody, admin)).hasStatusOk();
        assertThat(put("/api/assets/" + kept, customerAssetBodyFor(keptBody, organizationB), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-384", value = "資産の関係と影響範囲には見られない顧客の資産を出さず、隠れた資産の先にある見える資産は出す")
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
    @Requirement(id = "R69-0-384")
    void impactListsTheVisibleAssetsBehindMoreHiddenOnesThanTheListedLimit() {
        String server = asset("影響の共用サーバー", null);
        String ownedByA = asset("ん A の端末", customer("a"));
        relate(ownedByA, server);
        jdbc.sql("""
                        INSERT INTO assets (type_id, name, attributes, owner_id)
                        SELECT :type, 'あ C の端末 ' || :run || '-' || n, '[]'::jsonb,
                               (SELECT id FROM users WHERE email = :owner)
                        FROM generate_series(1, :count) AS n
                        """)
                .param("type", UUID.fromString(assetType))
                .param("run", run)
                .param("owner", customer("c"))
                .param("count", ImpactAnalysis.MAX_LISTED + 1)
                .update();
        jdbc.sql("""
                        INSERT INTO asset_relations (from_id, to_id, kind)
                        SELECT a.id, :server, 'DEPENDS_ON' FROM assets a WHERE a.name LIKE 'あ C の端末 ' || :run || '-%'
                        """).param("server", UUID.fromString(server)).param("run", run).update();

        MvcTestResult impact = get("/api/assets/" + server + "/impact", agentA);

        assertThat(readAll(impact, "$.assets[*].id")).containsExactly(ownedByA);
        assertThat(impact).bodyJson().extractingPath("$.truncated").isEqualTo(false);
        assertThat(readAll(get("/api/assets/" + server + "/impact", admin), "$.assets[*].id"))
                .hasSize(ImpactAnalysis.MAX_LISTED);
    }

    @Test
    @Requirement(id = "R69-0-385", value = "依頼の資産を結び直しても、エージェントが見られない資産の結び付きは残る")
    void linkingAssetsKeepsTheOnesTheAgentCannotSee() {
        String ownedByA = asset("A の端末", customer("a"));
        String ownedByB = asset("B の端末", customer("b"));
        String ownedByC = asset("C の端末", customer("c"));
        String service = createService("メール " + run, "TIER_2", admin);
        assertThat(put(
                        "/api/service-catalog/" + service + "/assets",
                        Map.of("assetIds", List.of(ownedByA, ownedByC)),
                        admin))
                .hasStatusOk();

        assertThat(readAll(get("/api/service-catalog/" + service + "/assets", agentA), "$[*].id"))
                .containsExactly(ownedByA);
        assertThat(put("/api/service-catalog/" + service + "/assets", Map.of("assetIds", List.of(ownedByC)), agentA))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(
                        put(
                                "/api/service-catalog/" + service + "/assets",
                                Map.of("assetIds", List.of(ownedByB)),
                                agentA),
                        "$[*].id"))
                .containsExactly(ownedByB);
        assertThat(readAll(get("/api/service-catalog/" + service + "/assets", admin), "$[*].id"))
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

    private String itService(String key, String agent, String... organizations) {
        assertThat(post("/api/services", Map.of("key", key, "name", "サービス " + key, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        "/api/services/" + key + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        openPortalOnlyTo(key, List.of(), List.of(organizations), admin);
        handOnlyTo(key, List.of(agent), admin);
        return key;
    }

    private String service(String desk) {
        return serviceIdOf(desk);
    }

    private void contract(String service, Map<String, String> party, String startsOn, @Nullable String endsOn) {
        Map<String, @Nullable Object> body = new HashMap<>(party);
        body.put("serviceId", service);
        body.put("startsOn", startsOn);
        body.put("endsOn", endsOn);
        assertThat(post("/api/contracts", body, admin)).hasStatus(HttpStatus.CREATED);
    }

    private List<String> itServices(RequestPostProcessor as) {
        return readAll(get("/api/services", as), "$[*].key");
    }

    private List<String> customers(RequestPostProcessor as) {
        return readAll(get("/api/customers?text=separation" + run + ".", as), "$[*].email");
    }

    private String submit(String desk, RequestPostProcessor as) {
        String type = read(get("/api/services/" + desk + "/request-types", as), "$[0].id");
        MvcTestResult created = post(
                "/api/services/" + desk + "/requests",
                Map.of("requestTypeId", type, "summary", "PC が動かない", "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private MvcTestResult submitWithAssets(String desk, RequestPostProcessor as, List<String> assets) {
        String type = read(get("/api/services/" + desk + "/request-types", as), "$[0].id");
        return post(
                "/api/services/" + desk + "/requests",
                Map.of(
                        "requestTypeId",
                        type,
                        "summary",
                        "機器が動かない",
                        "details",
                        "",
                        "answers",
                        Map.of(),
                        "assetIds",
                        assets),
                as);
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

    private String customerAsset(String name, String kind, String customerId, RequestPostProcessor by) {
        MvcTestResult created = post("/api/assets", customerAssetBody(name, kind, customerId), by);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private static Map<String, @Nullable Object> customerAssetBodyFor(
            Map<String, @Nullable Object> body, String organization) {
        Map<String, @Nullable Object> moved = new HashMap<>(body);
        moved.put("customer", Map.of("kind", "ORGANIZATION", "id", organization));
        return moved;
    }

    private Map<String, @Nullable Object> customerAssetBody(String name, String kind, String customerId) {
        Map<String, @Nullable Object> body = assetBody(name + " " + token(), null);
        body.put("customer", Map.of("kind", kind, "id", customerId));
        return body;
    }

    private void relate(String from, String to) {
        assertThat(post("/api/assets/" + from + "/relations", Map.of("targetId", to, "kind", "DEPENDS_ON"), admin))
                .hasStatus(HttpStatus.CREATED);
    }
}
