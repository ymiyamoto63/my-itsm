package com.example.backend.servicedesk.intakeservice;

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

class ContractedServiceApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private int run;
    private String desk = "";
    private String mail = "";
    private String vpn = "";
    private String mailType = "";
    private String vpnType = "";
    private String generalType = "";
    private String organization = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet();
        admin = signedIn("contracted.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("contracted.agent@example.com", "担当者", "AGENT");
        customer = signedIn(customerEmail(), "契約 太郎", "CUSTOMER");
        desk = "IS" + run;
        assertThat(post("/api/support-desks", Map.of("key", desk, "name", "サポート窓口 " + desk, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        mail = service("メール", desk);
        vpn = service("VPN", desk);
        mailType = type("メールの相談");
        vpnType = type("VPN の相談");
        generalType = type("そのほかの相談");
        assertThat(assign(mailType, mail, admin)).hasStatusOk();
        assertThat(assign(vpnType, vpn, admin)).hasStatusOk();
        organization = read(post("/api/organizations", Map.of("name", "契約先 " + desk), admin), "$.id");
        assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", customerEmail()), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", mail, "organizationId", organization, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void anAdminTiesARequestTypeToAServiceTheSupportDeskHandles() {
        assertThat(get(servicePath(mailType), agent))
                .bodyJson()
                .extractingPath("$.service.name")
                .isEqualTo(name("メール"));
        assertThat(get(servicePath(generalType), agent))
                .bodyJson()
                .extractingPath("$.service")
                .isNull();

        String elsewhere = service("別のサポート窓口のサービス", null);
        assertThat(assign(generalType, elsewhere, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(assign(generalType, "00000000-0000-0000-0000-000000000000", admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(assign(generalType, vpn, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(servicePath(generalType), customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(
                        "/api/support-desks/" + desk + "/request-types/00000000-0000-0000-0000-000000000000/service",
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(assign(generalType, vpn, admin))
                .bodyJson()
                .extractingPath("$.service.name")
                .isEqualTo(name("VPN"));
        assertThat(get(servicePath(generalType), agent))
                .bodyJson()
                .extractingPath("$.service.id")
                .isEqualTo(vpn);
        assertThat(readAll(
                        get("/api/audit-log?area=SUPPORT_DESKS", admin),
                        "$.entries[?(@.subject == '" + desk + " / そのほかの相談')].changes[?(@.field == 'service')].after"))
                .containsExactly(name("VPN"));

        assertThat(assign(vpnType, null, admin))
                .bodyJson()
                .extractingPath("$.service")
                .isNull();
        assertThat(readAll(
                        get("/api/audit-log?area=SUPPORT_DESKS", admin),
                        "$.entries[?(@.subject == '" + desk + " / VPN の相談')].changes[?(@.field == 'service')].before"))
                .containsExactly(name("VPN"), "");
    }

    @Test
    void anOpenPortalOffersEveryRequestType() {
        assertThat(readAll(get(typesPath(), customer), "$[*].id")).contains(mailType, vpnType, generalType);
        assertThat(submit(vpnType)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void aContractedPortalOffersOnlyTheRequestTypesOfContractedServices() {
        limitToContracts();

        assertThat(readAll(get(typesPath(), customer), "$[*].id")).containsExactlyInAnyOrder(mailType, generalType);
        assertThat(get(typesPath() + "/" + vpnType, customer)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(vpnType)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(mailType)).hasStatus(HttpStatus.CREATED);
        assertThat(submit(generalType)).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get(typesPath(), agent), "$[*].id")).contains(mailType, vpnType, generalType);
    }

    @Test
    void agentsSeeTheServiceARequestCameInForAndTheReportersContracts() {
        String viaMail = read(submit(mailType), "$.key");
        String general = read(submit(generalType), "$.key");
        assertThat(assign(mailType, vpn, admin)).hasStatusOk();

        assertThat(get("/api/requests/" + viaMail + "/intake", agent))
                .bodyJson()
                .isStrictlyEqualTo("""
                {"service": {"id": "%s", "name": "%s"},
                 "contracts": [{"party": {"kind": "ORGANIZATION", "name": "契約先 %s"},
                                "startsOn": "2000-01-01", "endsOn": null,
                                "plan": "標準", "options": [], "applied": true}],
                 "appliedPlan": "標準"}""".formatted(mail, name("メール"), desk));
        assertThat(get("/api/requests/" + general + "/intake", agent))
                .bodyJson()
                .isStrictlyEqualTo("""
                {"service": null, "contracts": [], "appliedPlan": null}""");
        assertThat(get("/api/requests/" + viaMail + "/intake", customer)).hasStatus(HttpStatus.FORBIDDEN);

        jdbc.sql("UPDATE support_desks SET agent_access = 'LISTED' WHERE key = :key")
                .param("key", desk)
                .update();
        assertThat(get("/api/requests/" + viaMail + "/intake", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private void limitToContracts() {
        assertThat(put("/api/support-desks/" + desk + "/portal-access", Map.of("access", "CONTRACTED"), admin))
                .hasStatusOk();
    }

    private String customerEmail() {
        return "contracted" + run + ".customer@example.com";
    }

    private String name(String service) {
        return service + " " + desk;
    }

    private String service(String service, @Nullable String supportDesk) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("name", name(service));
        body.put("description", "");
        body.put("tier", "TIER_3");
        body.put("supportDesk", supportDesk);
        return read(post("/api/services", body, admin), "$.id");
    }

    private String type(String name) {
        return read(
                post(
                        typesPath(),
                        Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private String typesPath() {
        return "/api/support-desks/" + desk + "/request-types";
    }

    private String servicePath(String type) {
        return typesPath() + "/" + type + "/service";
    }

    private MvcTestResult assign(String type, @Nullable String service, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("serviceId", service);
        return put(servicePath(type), body, as);
    }

    private MvcTestResult submit(String type) {
        return post(
                "/api/support-desks/" + desk + "/requests",
                Map.of("requestTypeId", type, "summary", "つながらない", "details", "", "answers", Map.of()),
                customer);
    }
}
