package com.example.backend.servicedesk.intakeservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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
    private RequestPostProcessor stranger;
    private int run;
    private String desk = "";
    private String service = "";
    private String type = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet();
        admin = signedIn("contracted.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("contracted.agent@example.com", "担当者", "AGENT");
        customer = signedIn(customerEmail(), "契約 太郎", "CUSTOMER");
        stranger = signedIn("contracted" + run + ".stranger@example.com", "契約なし 次郎", "CUSTOMER");
        desk = "IS" + run;
        assertThat(post("/api/services", Map.of("key", desk, "name", "メール " + desk, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        service = serviceIdOf(desk);
        type = read(
                post(
                        "/api/services/" + desk + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void onlyCustomersWithAContractUseAServiceOtherThanTheServiceOfThisApp() {
        assertThat(submit(stranger)).hasStatus(HttpStatus.CREATED);

        openPortalOnlyTo(desk, List.of(customerEmail()), List.of(), admin);

        assertThat(submit(customer)).hasStatus(HttpStatus.CREATED);
        assertThat(submit(stranger)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-47", value = "エージェントは依頼の画面で、依頼の届いたサービスと報告者の契約と、依頼に当てはめたプランを見られ、お客様は見られない")
    void agentsSeeTheServiceOfARequestAndTheReportersContracts() {
        openPortalOnlyTo(desk, List.of(customerEmail()), List.of(), admin);
        String key = read(submit(customer), "$.key");

        assertThat(get("/api/requests/" + key + "/intake", agent)).bodyJson().isLenientlyEqualTo("""
                {"service": {"id": "%s", "name": "メール %s"},
                 "contracts": [{"party": {"kind": "ORGANIZATION"},
                                "startsOn": "2000-01-01", "endsOn": null,
                                "plan": "標準", "options": [], "applied": true}],
                 "appliedPlan": "標準"}""".formatted(
                        service, desk));
        assertThat(get("/api/requests/" + key + "/intake", customer)).hasStatus(HttpStatus.FORBIDDEN);

        handOnlyTo(desk, List.of(), admin);
        assertThat(get("/api/requests/" + key + "/intake", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-48", value = "報告者に契約の無いサービスへの依頼は、契約もプランも当てはめずに受け付ける")
    void aRequestToTheServiceOfThisAppHasNoContract() {
        String key = read(submit(stranger), "$.key");

        assertThat(get("/api/requests/" + key + "/intake", agent)).bodyJson().isStrictlyEqualTo("""
                {"service": {"id": "%s", "name": "メール %s"}, "contracts": [], "appliedPlan": null}""".formatted(
                        service, desk));
    }

    private String customerEmail() {
        return "contracted" + run + ".customer@example.com";
    }

    private MvcTestResult submit(RequestPostProcessor as) {
        return post(
                "/api/services/" + desk + "/requests",
                Map.of("requestTypeId", type, "summary", "つながらない", "details", "", "answers", Map.of()),
                as);
    }
}
