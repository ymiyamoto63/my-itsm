package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CustomerCompanyApiTest extends ApiTest {

    private static final AtomicInteger NAMES = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String name = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("company.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("company.agent@example.com", "担当者", "AGENT");
        alice = signedIn("company.alice@example.com", "アリス", "CUSTOMER");
        name = "顧客企業 " + NAMES.incrementAndGet();
    }

    @Test
    @Requirement(id = "R69-0-195", value = "管理者は顧客企業を作り、名前を変え、組織の無い顧客企業だけを消せる")
    void adminManagesCustomerCompanies() {
        MvcTestResult created = createCompany(" " + name + " ");
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        assertThat(created).bodyJson().extractingPath("$.name").isEqualTo(name);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.organizations")
                .asArray()
                .isEmpty();
        assertThat(created.getResponse().getHeader("Location")).isEqualTo("/api/customer-companies/" + id);
        assertThat(companyNames()).contains(name);

        MvcTestResult renamed = put("/api/customer-companies/" + id, Map.of("name", name + " ホールディングス"), admin);
        assertThat(renamed).hasStatusOk().bodyJson().extractingPath("$.name").isEqualTo(name + " ホールディングス");
        assertThat(companyNames()).contains(name + " ホールディングス").doesNotContain(name);

        assertThat(delete("/api/customer-companies/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(companyNames()).doesNotContain(name + " ホールディングス");
        assertThat(delete("/api/customer-companies/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/customer-companies/" + id, Map.of("name", "x"), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-193")
    void namesAreRequiredAndUniqueIgnoringCase() {
        String id = read(createCompany(name), "$.id");
        String other = read(createCompany(name + " 別"), "$.id");

        assertThat(createCompany(name.toUpperCase(Locale.ROOT))).hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/customer-companies/" + other, Map.of("name", name), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(createCompany("  ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(createCompany("あ".repeat(101))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/customer-companies/" + id, Map.of("name", name), admin))
                .hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-196", value = "組織は選んだ顧客企業に属し、選ばずに作ると同じ名前の顧客企業ができ、ほかの顧客企業に移せる")
    void organizationsBelongToTheChosenCompanyOrToANewOneOfTheSameName() {
        String company = read(createCompany(name), "$.id");

        String branch = read(createOrganization(name + " 大阪支店", company), "$.id");
        String alone = read(post("/api/organizations", Map.of("name", name + " 単独"), admin), "$.id");

        assertThat(organizationsOf(name)).containsExactly(branch);
        assertThat(organizationsOf(name + " 単独")).containsExactly(alone);
        assertThat(createOrganization(name + " 不明", UUID.randomUUID().toString()))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(companyNames()).doesNotContain(name + " 不明");
        assertThat(post("/api/organizations", Map.of("name", name), admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(organizationNames()).doesNotContain(name);
    }

    @Test
    @Requirement(id = "R69-0-196")
    void organizationsMoveBetweenCompanies() {
        String from = read(createCompany(name), "$.id");
        String to = read(createCompany(name + " 新"), "$.id");
        String branch = read(createOrganization(name + " 支店", from), "$.id");

        MvcTestResult moved = move(branch, to, admin);
        assertThat(moved).hasStatusOk().bodyJson().extractingPath("$.name").isEqualTo(name + " 支店");
        assertThat(organizationsOf(name)).isEmpty();
        assertThat(organizationsOf(name + " 新")).containsExactly(branch);
        assertThat(move(branch, to, admin)).hasStatusOk();
        assertThat(move(branch, UUID.randomUUID().toString(), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(move(UUID.randomUUID().toString(), to, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/organizations/" + branch + "/company", Map.of(), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-195")
    void onlyEmptyCompaniesCanBeDeleted() {
        String company = read(createCompany(name), "$.id");
        String branch = read(createOrganization(name + " 支店", company), "$.id");

        assertThat(delete("/api/customer-companies/" + company, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/organizations/" + branch, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/customer-companies/" + company, admin)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R69-0-194")
    void onlyAdminsSeeAndManageCompanies() {
        String company = read(createCompany(name), "$.id");
        String branch = read(createOrganization(name + " 支店", company), "$.id");

        for (RequestPostProcessor other : List.of(agent, alice)) {
            assertThat(get("/api/customer-companies", other)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(post("/api/customer-companies", Map.of("name", name + " x"), other))
                    .hasStatus(HttpStatus.FORBIDDEN);
            assertThat(put("/api/customer-companies/" + company, Map.of("name", "x"), other))
                    .hasStatus(HttpStatus.FORBIDDEN);
            assertThat(delete("/api/customer-companies/" + company, other)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(move(branch, company, other)).hasStatus(HttpStatus.FORBIDDEN);
        }
    }

    private MvcTestResult createCompany(String companyName) {
        return post("/api/customer-companies", Map.of("name", companyName), admin);
    }

    private MvcTestResult createOrganization(String organizationName, String company) {
        return post("/api/organizations", Map.of("name", organizationName, "companyId", company), admin);
    }

    private MvcTestResult move(String organization, String company, RequestPostProcessor as) {
        return put("/api/organizations/" + organization + "/company", Map.of("companyId", company), as);
    }

    private List<String> companyNames() {
        MvcTestResult result = get("/api/customer-companies", admin);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].name");
    }

    private List<String> organizationNames() {
        return readAll(get("/api/customer-companies", admin), "$[*].organizations[*].name");
    }

    private List<String> organizationsOf(String companyName) {
        return readAll(
                get("/api/customer-companies", admin), "$[?(@.name == '" + companyName + "')].organizations[*].id");
    }
}
