package com.example.backend.servicedesk.request;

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

class SharedRequestApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private RequestPostProcessor carol;
    private RequestPostProcessor dave;
    private String supportDeskKey = "";
    private String typeId = "";
    private String organizationId = "";
    private String organizationName = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("shared.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("shared.agent@example.com", "担当者", "AGENT");
        alice = signedIn("shared.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("shared.bob@example.com", "ボブ", "CUSTOMER");
        carol = signedIn("shared.carol@example.com", "キャロル", "CUSTOMER");
        dave = signedIn("shared.dave@example.com", "デイブ", "CUSTOMER");

        int n = KEYS.incrementAndGet();
        supportDeskKey = "SH" + n;
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "共有", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/support-desks/" + supportDeskKey + "/request-types",
                Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                admin);
        typeId = read(type, "$.id");

        organizationName = "営業部 " + n;
        organizationId = read(post("/api/organizations", Map.of("name", organizationName), admin), "$.id");
        join("shared.alice@example.com");
        join("shared.bob@example.com");
    }

    @Test
    void membersOfTheOrganizationSeeASharedRequest() {
        MvcTestResult created = submit(organizationId);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.sharedWith.id").isEqualTo(organizationId);
        assertThat(created).bodyJson().extractingPath("$.sharedWith.name").isEqualTo(organizationName);
        String key = read(created, "$.key");

        assertThat(mine(bob)).contains(key);
        assertThat(get("/api/requests/" + key, bob)).hasStatusOk();
        assertThat(get("/api/requests/" + key + "/activity", bob)).hasStatusOk();
        assertThat(mine(carol)).doesNotContain(key);
        assertThat(get("/api/requests/" + key, carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key, agent))
                .bodyJson()
                .extractingPath("$.sharedWith.name")
                .isEqualTo(organizationName);
    }

    @Test
    void unsharedRequestsStayWithTheReporter() {
        MvcTestResult created = submit(null);
        String key = read(created, "$.key");

        assertThat(created).bodyJson().extractingPath("$.sharedWith").isNull();
        assertThat(mine(alice)).contains(key);
        assertThat(mine(bob)).doesNotContain(key);
        assertThat(get("/api/requests/" + key, bob)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void membersMayReplyButOnlyTheReporterResolves() {
        String key = read(submit(organizationId), "$.key");
        assertThat(get("/api/requests/" + key, bob))
                .bodyJson()
                .extractingPath("$.reporterActions")
                .asArray()
                .containsExactly("REPLY");

        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "私も同じです"), bob))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + key + "/resolve", Map.of(), bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + key + "/activity", alice))
                .bodyJson()
                .extractingPath("$[0].actor.displayName")
                .isEqualTo("ボブ");
    }

    @Test
    void requestsCanBeSharedOnlyWithTheReportersOrganizations() {
        String other = read(post("/api/organizations", Map.of("name", organizationName + " 別"), admin), "$.id");

        assertThat(submit(other)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(UUID.randomUUID().toString())).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theReporterSharesARequestAfterSubmittingIt() {
        String key = read(submit(null), "$.key");

        MvcTestResult shared = share(key, organizationId, alice);
        assertThat(shared).hasStatusOk();
        assertThat(shared).bodyJson().extractingPath("$.sharedWith.name").isEqualTo(organizationName);
        assertThat(mine(bob)).contains(key);

        MvcTestResult unshared = share(key, null, alice);
        assertThat(unshared).hasStatusOk();
        assertThat(unshared).bodyJson().extractingPath("$.sharedWith").isNull();
        assertThat(mine(bob)).doesNotContain(key);
        assertThat(mine(alice)).contains(key);
    }

    @Test
    void onlyTheReporterChangesWhoSeesARequest() {
        String key = read(submit(organizationId), "$.key");

        assertThat(share(key, null, bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(share(key, null, carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(share(key, null, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mine(bob)).contains(key);
    }

    @Test
    void aRequestIsSharedOnlyWithTheReportersOrganizations() {
        String key = read(submit(null), "$.key");
        String other = read(post("/api/organizations", Map.of("name", organizationName + " 外"), admin), "$.id");

        assertThat(share(key, other, alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/requests/" + key, alice))
                .bodyJson()
                .extractingPath("$.sharedWith")
                .isNull();
    }

    @Test
    void leavingTheOrganizationHidesItsRequests() {
        String key = read(submit(organizationId), "$.key");

        assertThat(delete("/api/organizations/" + organizationId + "/members/" + idOf("shared.bob@example.com"), admin))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mine(bob)).doesNotContain(key);
        assertThat(get("/api/requests/" + key, bob)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void deletingTheOrganizationUnsharesItsRequests() {
        String key = read(submit(organizationId), "$.key");

        assertThat(delete("/api/organizations/" + organizationId, admin)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get("/api/requests/" + key, alice))
                .bodyJson()
                .extractingPath("$.sharedWith")
                .isNull();
        assertThat(get("/api/requests/" + key, bob)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void membersHearAboutSharedRequests() {
        MvcTestResult bobStream = mvc.get().uri("/api/updates").with(bob).asyncExchange();
        MvcTestResult carolStream = mvc.get().uri("/api/updates").with(carol).asyncExchange();

        String key = read(submit(organizationId), "$.key");

        assertThat(body(bobStream)).contains(key);
        assertThat(body(carolStream)).doesNotContain(key);
    }

    private void join(String email) {
        assertThat(post("/api/organizations/" + organizationId + "/members", Map.of("email", email), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void aRequestIsSharedOnlyWithAnOrganizationTheSupportDeskServes() {
        String other = read(post("/api/organizations", Map.of("name", "経理部 " + supportDeskKey), admin), "$.id");
        assertThat(post("/api/organizations/" + other + "/members", Map.of("email", "shared.alice@example.com"), admin))
                .hasStatus(HttpStatus.CREATED);
        String sharable = "/api/support-desks/" + supportDeskKey + "/sharing-targets";
        assertThat(readAll(get(sharable, alice), "$[*].id")).contains(organizationId, other);
        openPortalOnlyTo(supportDeskKey, List.of(), List.of(organizationId), admin);

        assertThat(readAll(get(sharable, alice), "$[*].name")).containsExactly(organizationName);
        assertThat(get(sharable, carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(other)).hasStatus(HttpStatus.BAD_REQUEST);
        String key = read(submit(organizationId), "$.key");
        assertThat(share(key, other, alice)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/requests/" + key, alice))
                .bodyJson()
                .extractingPath("$.sharedWith.id")
                .isEqualTo(organizationId);
        assertThat(share(key, null, alice)).hasStatusOk();
    }

    @Test
    void aRequestSharedWithTheWholeCompanyReachesEveryOrganizationOfIt() {
        String company = read(post("/api/customer-companies", Map.of("name", "東西商事 " + supportDeskKey), admin), "$.id");
        String head = companyOrganization("本社 " + supportDeskKey, company, "shared.alice@example.com");
        String branch = companyOrganization("支店 " + supportDeskKey, company, "shared.dave@example.com");
        String sharable = "/api/support-desks/" + supportDeskKey + "/sharing-targets";
        MvcTestResult targets = get(sharable, alice);
        assertThat(readAll(targets, "$[?(@.kind == 'ORGANIZATION')].id")).contains(organizationId, head);
        assertThat(readAll(targets, "$[?(@.kind == 'COMPANY')].name")).contains("東西商事 " + supportDeskKey);
        assertThat(readAll(targets, "$[?(@.kind == 'COMPANY')].name")).doesNotContain(organizationName);

        MvcTestResult created = submit(company);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.sharedWith")
                .isEqualTo(Map.of("kind", "COMPANY", "id", company, "name", "東西商事 " + supportDeskKey));
        String key = read(created, "$.key");

        assertThat(mine(dave)).contains(key);
        assertThat(readAll(get("/api/customer-companies/mine", dave), "$[*].name"))
                .contains("東西商事 " + supportDeskKey);
        assertThat(readAll(get("/api/customer-companies/mine", carol), "$[*].id"))
                .doesNotContain(company);
        assertThat(get("/api/requests/" + key, dave)).hasStatusOk();
        assertThat(get("/api/requests/" + key, carol)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key, bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(branch).isNotBlank();

        assertThat(share(key, organizationId, alice)).hasStatusOk();
        assertThat(get("/api/requests/" + key, dave)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(share(key, company, carol)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aCompanyIsSharableOnlyWhenTheSupportDeskServesTheWholeCompany() {
        String company = read(post("/api/customer-companies", Map.of("name", "南北工業 " + supportDeskKey), admin), "$.id");
        String head = companyOrganization("南北本社 " + supportDeskKey, company, "shared.alice@example.com");
        companyOrganization("南北支店 " + supportDeskKey, company, "shared.dave@example.com");
        openPortalOnlyTo(supportDeskKey, List.of(), List.of(head), admin);
        String sharable = "/api/support-desks/" + supportDeskKey + "/sharing-targets";

        assertThat(readAll(get(sharable, alice), "$[*].id")).containsExactly(head);
        assertThat(submit(company)).hasStatus(HttpStatus.BAD_REQUEST);

        String service = read(
                post(
                        "/api/services",
                        Map.of(
                                "name",
                                "南北 " + supportDeskKey,
                                "description",
                                "",
                                "tier",
                                "TIER_3",
                                "supportDesk",
                                supportDeskKey),
                        admin),
                "$.id");
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", service, "companyId", company, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(readAll(get(sharable, alice), "$[*].kind")).contains("COMPANY");
        assertThat(submit(company)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void aCompanyWithOneOrganizationIsSharedThroughThatOrganization() {
        String company = read(post("/api/customer-companies", Map.of("name", "単独商事 " + supportDeskKey), admin), "$.id");
        String only = companyOrganization("単独本社 " + supportDeskKey, company, "shared.alice@example.com");
        String sharable = "/api/support-desks/" + supportDeskKey + "/sharing-targets";

        MvcTestResult targets = get(sharable, alice);
        assertThat(readAll(targets, "$[?(@.kind == 'ORGANIZATION')].id")).contains(only);
        assertThat(readAll(targets, "$[?(@.kind == 'COMPANY')].id")).doesNotContain(company);
        assertThat(submit(company)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(only)).hasStatus(HttpStatus.CREATED);
    }

    private String companyOrganization(String name, String company, String member) {
        String id = read(post("/api/organizations", Map.of("name", name, "companyId", company), admin), "$.id");
        assertThat(post("/api/organizations/" + id + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
        return id;
    }

    private MvcTestResult submit(@Nullable String sharedWith) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("requestTypeId", typeId);
        body.put("summary", "請求書が届かない");
        body.put("details", "");
        body.put("answers", Map.of());
        body.put("sharedWith", sharedWith);
        return post("/api/support-desks/" + supportDeskKey + "/requests", body, alice);
    }

    private MvcTestResult share(String key, @Nullable String target, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("sharedWith", target);
        return put("/api/requests/" + key + "/sharing", body, as);
    }

    private List<String> mine(RequestPostProcessor as) {
        MvcTestResult result = get("/api/requests/mine", as);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].key");
    }
}
