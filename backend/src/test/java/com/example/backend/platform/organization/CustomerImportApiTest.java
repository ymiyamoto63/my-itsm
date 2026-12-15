package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.platform.identity.application.UserAdministration;
import com.example.backend.platform.organization.domain.CustomerCompanyName;
import com.example.backend.platform.organization.domain.OrganizationName;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CustomerImportApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private String run = "";
    private String company = "";
    private String organization = "";
    private String member = "";
    private String outsider = "";

    @BeforeEach
    void setUp() {
        run = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("customer-import.admin@example.com", "管理者", "ADMIN");
        signedIn("customer-import.agent@example.com", "担当者", "AGENT");
        company = "取り込みの企業 " + run;
        organization = "取り込みの本社 " + run;
        member = "customer-import." + run + ".member@example.com";
        outsider = "customer-import." + run + ".outsider@example.com";
        signedIn(member, "メンバー", "CUSTOMER");
        signedIn(outsider, "部外者", "CUSTOMER");
        String companyId = read(post("/api/customer-companies", Map.of("name", company), admin), "$.id");
        String organizationId =
                read(post("/api/organizations", Map.of("name", organization, "companyId", companyId), admin), "$.id");
        assertThat(post("/api/organizations/" + organizationId + "/members", Map.of("email", member), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-198", value = "取り込みの確かめは取り込めない行をすべて理由とともに返し、問題が 1 つでもあれば何も保存しない")
    void aCheckReportsEveryRowThatCannotBeImportedAndSavesNothing() {
        List<Map<String, String>> rows = List.of(
                row("", "", "", ""),
                row("あ".repeat(101), "", "", ""),
                row(company, "あ".repeat(101), "", ""),
                row("別の企業 " + run, organization, "", ""),
                row(company, "", member, ""),
                row(company, organization, "not-an-email", ""),
                row(company, organization, "customer-import.agent@example.com", ""),
                row(company, organization, "new" + run + "@example.com", ""),
                row(company, organization, "new" + run + "@example.com", "あ".repeat(101)),
                row("新しい企業 " + run, "新しい拠点 " + run, "", ""),
                row("別の新しい企業 " + run, "新しい拠点 " + run, "", ""));

        MvcTestResult checked = post("/api/customer-companies/import/check", Map.of("rows", rows), admin);

        assertThat(checked).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"rows": 11, "imported": false, "companies": 1, "organizations": 1, "invitations": 0,
                 "memberships": 0,
                 "problems": [
                   {"row": 1, "problem": "COMPANY_MISSING"},
                   {"row": 2, "problem": "COMPANY_TOO_LONG"},
                   {"row": 3, "problem": "ORGANIZATION_TOO_LONG"},
                   {"row": 4, "problem": "ORGANIZATION_IN_OTHER_COMPANY"},
                   {"row": 5, "problem": "ORGANIZATION_MISSING"},
                   {"row": 6, "problem": "INVALID_EMAIL"},
                   {"row": 7, "problem": "NOT_A_CUSTOMER"},
                   {"row": 8, "problem": "NAME_MISSING"},
                   {"row": 9, "problem": "NAME_TOO_LONG"},
                   {"row": 11, "problem": "ORGANIZATION_IN_OTHER_COMPANY"}]}
                """);
        assertThat(post("/api/customer-companies/import", Map.of("rows", rows), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.imported")
                .isEqualTo(false);
        assertThat(companyNamed("新しい企業 " + run)).isZero();
        assertThat(mailpit.receivedBy("new" + run + "@example.com")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-198")
    void namesAtTheLimitPassTheCheck() {
        List<Map<String, String>> rows = List.of(row(
                run + "社".repeat(CustomerCompanyName.LIMIT - run.length()),
                run + "拠".repeat(OrganizationName.LIMIT - run.length()),
                "limit" + run + "@example.com",
                "名".repeat(UserAdministration.DISPLAY_NAME_LIMIT)));

        assertThat(post("/api/customer-companies/import/check", Map.of("rows", rows), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.problems")
                .asArray()
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-197", value = "管理者は顧客企業・組織・お客様の表を 1000 行まで取り込め、無い顧客企業と組織を作り、アカウントの無いお客様を招待する")
    void anImportCreatesTheMissingCompaniesAndOrganizationsAndInvitesNewCustomers() {
        String newcomer = "Customer-Import." + run + ".NEW@example.com";
        String newcomerAddress = newcomer.toLowerCase(java.util.Locale.ROOT);
        String newCompany = "新しい企業 " + run;
        String newOrganization = "新しい拠点 " + run;
        List<Map<String, String>> rows = List.of(
                row(" " + company.toUpperCase(java.util.Locale.ROOT) + " ", organization, member, ""),
                row(company, organization, outsider, "名前は使わない"),
                row(newCompany, "", "", ""),
                row(newCompany, newOrganization, newcomer, " 新人 一郎 "),
                row(newCompany.toUpperCase(java.util.Locale.ROOT), newOrganization, newcomerAddress, "別の名前"),
                row(company, organization + " 2", newcomerAddress, ""));

        MvcTestResult checked = post("/api/customer-companies/import/check", Map.of("rows", rows), admin);
        assertThat(checked).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"rows": 6, "imported": false, "companies": 1, "organizations": 2, "invitations": 1,
                 "memberships": 3, "problems": []}
                """);
        assertThat(companyNamed(newCompany)).isZero();

        MvcTestResult imported = post("/api/customer-companies/import", Map.of("rows", rows), admin);

        assertThat(imported).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"rows": 6, "imported": true, "companies": 1, "organizations": 2, "invitations": 1,
                 "memberships": 3, "problems": []}
                """);
        assertThat(companyNamed(newCompany)).isOne();
        assertThat(companyNamed(company)).isOne();
        assertThat(jdbc.sql("""
                        SELECT o.name FROM organization_members m
                        JOIN organizations o ON o.id = m.organization_id
                        JOIN users u ON u.id = m.user_id
                        WHERE u.email = :email ORDER BY o.name
                        """)
                        .param("email", newcomerAddress)
                        .query(String.class)
                        .list())
                .containsExactly(organization + " 2", newOrganization);
        assertThat(jdbc.sql("""
                        SELECT c.name FROM organizations o JOIN customer_companies c ON c.id = o.company_id
                        WHERE o.name = :name
                        """)
                        .param("name", organization + " 2")
                        .query(String.class)
                        .single())
                .isEqualTo(company);
        assertThat(jdbc.sql("SELECT display_name || ' ' || role FROM users WHERE email = :email")
                        .param("email", newcomerAddress)
                        .query(String.class)
                        .single())
                .isEqualTo("新人 一郎 CUSTOMER");
        assertThat(jdbc.sql("SELECT display_name FROM users WHERE email = :email")
                        .param("email", outsider)
                        .query(String.class)
                        .single())
                .isEqualTo("部外者");
        assertThat(mailpit.receivedBy(newcomerAddress))
                .extracting(ReceivedMail::subject)
                .containsExactly("サービスデスクへの招待");
        assertThat(mailpit.receivedBy(outsider)).isEmpty();

        assertThat(post("/api/customer-companies/import", Map.of("rows", rows), admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"rows": 6, "imported": true, "companies": 0, "organizations": 0, "invitations": 0,
                         "memberships": 0, "problems": []}
                        """);
        assertThat(mailpit.receivedBy(newcomerAddress)).hasSize(1);
    }

    @Test
    @Requirement(id = "R69-0-197")
    void onlyAdminsImportAtMostAThousandRows() {
        RequestPostProcessor agent = signedIn("customer-import.agent@example.com", "担当者", "AGENT");
        RequestPostProcessor customer = signedIn(member, "メンバー", "CUSTOMER");
        Map<String, Object> body = Map.of("rows", List.of(row(company, "", "", "")));
        for (String uri : List.of("/api/customer-companies/import/check", "/api/customer-companies/import")) {
            assertThat(post(uri, body, agent)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(post(uri, body, customer)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(post(uri, body, anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        }
        List<Map<String, String>> thousand = IntStream.range(0, 1000)
                .mapToObj(index -> row(company, "", "", ""))
                .toList();
        assertThat(post("/api/customer-companies/import/check", Map.of("rows", thousand), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.rows")
                .isEqualTo(1000);
        List<Map<String, String>> tooMany = IntStream.range(0, 1001)
                .mapToObj(index -> row(company, "", "", ""))
                .toList();
        assertThat(post("/api/customer-companies/import/check", Map.of("rows", tooMany), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/customer-companies/import", Map.of("rows", tooMany), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(JsonPath.<Integer>read(
                        body(post("/api/customer-companies/import/check", Map.of("rows", List.of()), admin)), "$.rows"))
                .isZero();
    }

    private int companyNamed(String name) {
        return jdbc.sql("SELECT count(*) FROM customer_companies WHERE name = :name")
                .param("name", name)
                .query(Integer.class)
                .single();
    }

    private static Map<String, String> row(String company, String organization, String email, String name) {
        return Map.of("company", company, "organization", organization, "email", email, "name", name);
    }
}
