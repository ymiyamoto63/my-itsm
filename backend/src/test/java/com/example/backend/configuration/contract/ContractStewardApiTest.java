package com.example.backend.configuration.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ContractStewardApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor lead;
    private RequestPostProcessor member;
    private String stamp = "";
    private String company = "";
    private String branch = "";
    private String own = "";
    private String other = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        stamp = "委譲の契約" + run + "-" + System.nanoTime();
        admin = signedIn("contractsteward.admin@example.com", "管理者", "ADMIN");
        String leadEmail = "contractsteward" + run + ".lead@example.com";
        String memberEmail = "contractsteward" + run + ".member@example.com";
        lead = signedIn(leadEmail, "契約の責任者", "AGENT");
        member = signedIn(memberEmail, "契約の社員", "AGENT");
        company = read(post("/api/customer-companies", Map.of("name", stamp + " 商事"), admin), "$.id");
        branch = read(post("/api/organizations", Map.of("name", stamp + " 大阪支店", "companyId", company), admin), "$.id");
        own = createService(stamp + " 回線", "TIER_2", admin);
        other = createService(stamp + " 基盤", "TIER_2", admin);
        handOnlyTo(itServiceKeyOf(own), List.of(leadEmail, memberEmail), admin);
        setDepartmentRole(itServiceKeyOf(own), leadEmail, "LEAD");
    }

    @Test
    @Requirement(id = "R62-2-1", value = "主管部の責任者は自部門のサービスの契約を結び、期間とプランを変え、消せる")
    void aLeadManagesTheContractsOfTheOwnDepartmentsService() {
        String id = read(post("/api/contracts", contract(own, "organizationId", branch), lead), "$.id");
        assertThat(readAll(get("/api/service-catalog/" + own + "/contracts", lead), "$[*].party.name"))
                .containsExactly(stamp + " 大阪支店");
        assertThat(put("/api/contracts/" + id, Map.of("startsOn", "2026-04-01", "endsOn", "2027-03-31"), lead))
                .hasStatusOk();
        String plan = read(get("/api/service-catalog/" + own + "/offering", lead), "$.plans[0].id");
        assertThat(put("/api/contracts/" + id + "/terms", Map.of("planId", plan, "optionIds", List.of()), lead))
                .hasStatusOk();
        assertThat(delete("/api/contracts/" + id, lead)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.subject == '" + stamp + " 回線 / " + stamp + " 大阪支店')].actor.displayName"))
                .containsExactly("契約の責任者", "契約の責任者", "契約の責任者");
    }

    @Test
    @Requirement(id = "R62-2-2", value = "責任者からは、ほかの部門のサービスの契約は見えず、顧客企業ごとの契約の一覧は管理者だけが見る")
    void aLeadDoesNotSeeOrChangeTheContractsOfOtherServices() {
        String others = read(post("/api/contracts", contract(other, "companyId", company), admin), "$.id");

        assertThat(get("/api/service-catalog/" + other + "/contracts", lead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/contracts/" + others, Map.of("startsOn", "2026-04-01"), lead))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/contracts/" + others, lead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/contracts", contract(other, "companyId", company), lead))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/customer-companies/" + company + "/contracts", lead))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get("/api/customer-companies/" + company + "/contracts", admin), "$[*].id"))
                .containsExactly(others);
    }

    @Test
    @Requirement(id = "R62-2-3", value = "責任者は契約の相手として、すべての顧客企業と組織から選べる。責任者でない社員は契約を扱えない")
    void aLeadPicksAnyCustomerAndOtherStaffDoNotManageContracts() {
        assertThat(readAll(get("/api/contract-parties", lead), "$[*].name")).contains(stamp + " 商事", stamp + " 大阪支店");
        assertThat(readAll(get("/api/contract-parties", lead), "$[?(@.id == '" + branch + "')].kind"))
                .containsExactly("ORGANIZATION");
        assertThat(get("/api/contract-parties", member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/service-catalog/" + own + "/contracts", member)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/contracts", contract(own, "companyId", company), member))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    private Map<String, Object> contract(String service, String partyField, String party) {
        Map<String, Object> body = new HashMap<>();
        body.put("serviceId", service);
        body.put(partyField, party);
        body.put("startsOn", "2026-04-01");
        return body;
    }
}
