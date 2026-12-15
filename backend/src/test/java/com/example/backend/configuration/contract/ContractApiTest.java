package com.example.backend.configuration.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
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

class ContractApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String stamp = "";
    private String company = "";
    private String branch = "";
    private String service = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("contract.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("contract.agent@example.com", "担当者", "AGENT");
        alice = signedIn("contract.alice@example.com", "アリス", "CUSTOMER");
        stamp = "契約" + RUNS.incrementAndGet() + "-" + System.nanoTime();
        company = read(post("/api/customer-companies", Map.of("name", stamp + " 商事"), admin), "$.id");
        branch = read(post("/api/organizations", Map.of("name", stamp + " 大阪支店", "companyId", company), admin), "$.id");
        service = createService(stamp + " PC 保守", "TIER_2", admin);
    }

    @Test
    @Requirement(id = "R69-0-312")
    void adminsContractServicesWithCompaniesAndTheirOrganizations() {
        MvcTestResult created = create(contract("companyId", company, "2026-04-01", null));
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        assertThat(created.getResponse().getHeader("Location")).isEqualTo("/api/contracts/" + id);
        assertThat(created)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "id",
                        id,
                        "service",
                        Map.of("id", service, "name", stamp + " PC 保守"),
                        "party",
                        Map.of("kind", "COMPANY", "id", company, "name", stamp + " 商事"),
                        "startsOn",
                        "2026-04-01")));
        assertThat(JsonPath.<Object>read(body(created), "$.endsOn")).isNull();
        String branchContract = read(create(contract("organizationId", branch, "2026-05-01", "2027-03-31")), "$.id");

        assertThat(readAll(get("/api/customer-companies/" + company + "/contracts", admin), "$[*].id"))
                .containsExactly(id, branchContract);
        assertThat(readAll(get("/api/customer-companies/" + company + "/contracts", admin), "$[*].party.kind"))
                .containsExactly("COMPANY", "ORGANIZATION");
        assertThat(readAll(get("/api/service-catalog/" + service + "/contracts", admin), "$[*].id"))
                .containsExactly(id, branchContract);
    }

    @Test
    @Requirement(id = "R69-0-313", value = "お客様は自分に効く契約を、プランとオプションとともに見られる")
    void customersSeeOnlyTheContractsThatApplyToThem() {
        String tokyo =
                read(post("/api/organizations", Map.of("name", stamp + " 東京支店", "companyId", company), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + branch + "/members",
                        Map.of("email", "contract.alice@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String whole = read(create(contract("companyId", company, "2026-04-01", null)), "$.id");
        String own = read(create(contract("organizationId", branch, "2025-04-01", "2026-03-31")), "$.id");
        var _ = read(create(contract("organizationId", tokyo, "2026-04-01", null)), "$.id");

        MvcTestResult mine = get("/api/contracts/mine", alice);

        assertThat(readAll(mine, "$[?(@.service.id == '%s')].id".formatted(service)))
                .containsExactlyInAnyOrder(whole, own);
        assertThat(readAll(get("/api/contracts/mine", agent), "$[*].id")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-312")
    void theContractPeriodChangesAndContractsCanBeDeleted() {
        String id = read(create(contract("companyId", company, "2026-04-01", null)), "$.id");

        MvcTestResult ended =
                put("/api/contracts/" + id, Map.of("startsOn", "2026-04-01", "endsOn", "2026-09-30"), admin);
        assertThat(ended).hasStatusOk().bodyJson().extractingPath("$.endsOn").isEqualTo("2026-09-30");
        assertThat(put("/api/contracts/" + id, Map.of("startsOn", "2026-04-01", "endsOn", "2026-03-31"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/contracts/" + id, Map.of("endsOn", "2026-09-30"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(delete("/api/contracts/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/service-catalog/" + service + "/contracts", admin), "$[*].id"))
                .isEmpty();
        assertThat(delete("/api/contracts/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/contracts/" + id, Map.of("startsOn", "2026-04-01"), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-312", value = "契約は 1 つのサービスと、顧客企業か組織のどちらか 1 つとの間で、開始日と省ける終了日で結び、終了日は開始日より前にできない")
    void aContractNamesOneKnownPartyAndAKnownService() {
        Map<String, Object> both = contract("companyId", company, "2026-04-01", null);
        both.put("organizationId", branch);
        Map<String, Object> unknownService = contract("companyId", company, "2026-04-01", null);
        unknownService.put("serviceId", UUID.randomUUID().toString());

        assertThat(create(both)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(Map.of("serviceId", service, "startsOn", "2026-04-01")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(unknownService)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(contract("companyId", UUID.randomUUID().toString(), "2026-04-01", null)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(contract("organizationId", UUID.randomUUID().toString(), "2026-04-01", null)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(contract("companyId", company, "2026-04-01", "2026-03-01")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/customer-companies/" + UUID.randomUUID() + "/contracts", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/service-catalog/" + UUID.randomUUID() + "/contracts", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-314", value = "組織を消すと、その組織の契約も無くなる")
    void contractsGoAwayWithTheirParty() {
        create(contract("organizationId", branch, "2026-04-01", null));
        String companyContract = read(create(contract("companyId", company, "2026-04-01", null)), "$.id");

        assertThat(delete("/api/organizations/" + branch, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/customer-companies/" + company + "/contracts", admin), "$[*].id"))
                .containsExactly(companyContract);
    }

    @Test
    void customersAndOtherStaffDoNotManageContracts() {
        String id = read(create(contract("companyId", company, "2026-04-01", null)), "$.id");

        for (RequestPostProcessor other : List.of(agent, alice)) {
            assertThat(get("/api/customer-companies/" + company + "/contracts", other))
                    .hasStatus(HttpStatus.FORBIDDEN);
            assertThat(post("/api/contracts", contract("companyId", company, "2026-04-01", null), other))
                    .hasStatus(HttpStatus.FORBIDDEN);
        }
        assertThat(get("/api/service-catalog/" + service + "/contracts", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/service-catalog/" + service + "/contracts", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/contracts/" + id, Map.of("startsOn", "2026-04-01"), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/contracts/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/contracts/" + id, alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-315", value = "契約の作成、期間・プラン・オプションの変更、削除は監査ログに残る")
    void contractChangesAreAudited() {
        String id = read(create(contract("companyId", company, "2026-04-01", null)), "$.id");
        put("/api/contracts/" + id, Map.of("startsOn", "2026-04-01", "endsOn", "2026-09-30"), admin);
        put("/api/contracts/" + id, Map.of("startsOn", "2026-04-01", "endsOn", "2026-09-30"), admin);
        delete("/api/contracts/" + id, admin);

        List<Map<String, Object>> entries = JsonPath.read(
                body(get("/api/audit-log?area=SERVICES", admin)),
                "$.entries[?(@.subject == '" + stamp + " PC 保守 / " + stamp + " 商事')]['action','changes']");
        assertThat(entries)
                .containsExactly(
                        Map.of("action", "CONTRACT_DELETED", "changes", List.of(change("2026-04-01 〜 2026-09-30", ""))),
                        Map.of(
                                "action",
                                "CONTRACT_CHANGED",
                                "changes",
                                List.of(change("2026-04-01 〜 ", "2026-04-01 〜 2026-09-30"))),
                        Map.of(
                                "action",
                                "CONTRACT_CREATED",
                                "changes",
                                List.of(
                                        change("", "2026-04-01 〜 "),
                                        Map.of("field", "plan", "before", "", "after", "標準"))));
    }

    private static Map<String, String> change(String before, String after) {
        return Map.of("field", "contractPeriod", "before", before, "after", after);
    }

    private MvcTestResult create(Map<String, Object> body) {
        return post("/api/contracts", body, admin);
    }

    private Map<String, Object> contract(String partyField, String party, String startsOn, @Nullable String endsOn) {
        Map<String, Object> body = new HashMap<>();
        body.put("serviceId", service);
        body.put(partyField, party);
        body.put("startsOn", startsOn);
        if (endsOn != null) {
            body.put("endsOn", endsOn);
        }
        return body;
    }
}
