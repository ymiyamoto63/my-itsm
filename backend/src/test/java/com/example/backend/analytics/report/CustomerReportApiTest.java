package com.example.backend.analytics.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CustomerReportApiTest extends ApiTest {

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itServiceKey = "";
    private String organization = "";
    private String company = "";
    private LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));

    @BeforeEach
    void setUp() {
        admin = signedIn("customer-report.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("customer-report.agent@example.com", "担当者", "AGENT");
        alice = signedIn("customer-report.alice@example.com", "アリス", "CUSTOMER");
        today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        itServiceKey = uniqueItServiceKey();
        assertThat(post(
                        "/api/services",
                        Map.of("key", itServiceKey, "name", "回線 " + itServiceKey, "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        organization = read(post("/api/organizations", Map.of("name", "レポートの拠点 " + UUID.randomUUID()), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + organization + "/members",
                        Map.of("email", "customer-report.alice@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        company = jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                .param("id", organization)
                .query(String.class)
                .single();
        openPortalOnlyTo(itServiceKey, List.of(), List.of(organization), admin);
    }

    @Test
    void theReportCountsTheRequestsOfEachContractOfTheCompany() {
        String type = createType();
        String resolved = submit(type);
        submit(type);
        submit(type);
        assertThat(transition(resolved, "RESOLVED", admin)).hasStatusOk();
        assertThat(put("/api/requests/" + resolved + "/satisfaction", Map.of("rating", 4, "comment", ""), alice))
                .hasStatusOk();
        String later = createService("後で始まる契約 " + itServiceKey, "TIER_3", admin);
        assertThat(post(
                        "/api/contracts",
                        Map.of(
                                "serviceId",
                                later,
                                "companyId",
                                company,
                                "startsOn",
                                today.plusDays(2).toString()),
                        admin))
                .hasStatus(HttpStatus.CREATED);

        MvcTestResult report = report(today.minusDays(1), today, admin);

        assertThat(report).hasStatusOk();
        assertThat(read(report, "$.from")).isEqualTo(today.minusDays(1).toString());
        assertThat(readAll(report, "$.contracts[*].serviceName")).containsExactly("回線 " + itServiceKey);
        assertThat(readAll(report, "$.contracts[*].party.id")).containsExactly(organization);
        assertThat(number(report, "$.contracts[0].created")).isEqualTo(3);
        assertThat(number(report, "$.contracts[0].resolved")).isEqualTo(1);
        assertThat(numbers(report, "$.contracts[0].ratings")).containsExactly(0, 0, 0, 1, 0);
        assertThat(readAll(report, "$.contracts[0].sla[*].metric")).isNotEmpty();
        assertThat(number(report, "$.contracts[0].sla[0].met") + number(report, "$.contracts[0].sla[0].breached"))
                .isLessThanOrEqualTo(3);

        assertThat(number(report(today.plusDays(1), today.plusDays(3), admin), "$.contracts[0].created"))
                .isZero();
        assertThat(readAll(report(today.plusDays(1), today.plusDays(3), admin), "$.contracts[*].serviceName"))
                .containsExactlyInAnyOrder("回線 " + itServiceKey, "後で始まる契約 " + itServiceKey);
    }

    @Test
    void agentsSeeOnlyTheContractsOfTheServicesTheyHandle() {
        jdbc.sql("DELETE FROM department_members WHERE user_id = :agent::uuid")
                .param("agent", idOf("customer-report.agent@example.com"))
                .update();
        assertThat(report(today, today, agent)).hasStatus(HttpStatus.NOT_FOUND);

        handOnlyTo(itServiceKey, List.of("customer-report.agent@example.com"), admin);
        String other = createService("ほかの契約 " + itServiceKey, "TIER_3", admin);
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", other, "companyId", company, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(readAll(report(today, today, agent), "$.contracts[*].serviceName"))
                .containsExactly("回線 " + itServiceKey);
        assertThat(readAll(report(today, today, admin), "$.contracts[*].serviceName"))
                .containsExactlyInAnyOrder("回線 " + itServiceKey, "ほかの契約 " + itServiceKey);
    }

    @Test
    void customersSeeTheReportOfTheContractsThatApplyToThem() {
        submit(createType());
        String companyWide = createService("企業の契約 " + itServiceKey, "TIER_3", admin);
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", companyWide, "companyId", company, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        RequestPostProcessor bob = signedIn("customer-report.bob@example.com", "ボブ", "CUSTOMER");
        String elsewhere =
                read(post("/api/organizations", Map.of("name", "ほかの企業 " + UUID.randomUUID()), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + elsewhere + "/members",
                        Map.of("email", "customer-report.bob@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);

        MvcTestResult mine = mine(today, today, alice);
        assertThat(mine).hasStatusOk();
        assertThat(readAll(mine, "$.contracts[*].serviceName")).contains("回線 " + itServiceKey, "企業の契約 " + itServiceKey);
        assertThat(numbers(mine, "$.contracts[?(@.serviceName == '回線 " + itServiceKey + "')].created"))
                .containsExactly(1);
        assertThat(readAll(mine(today, today, bob), "$.contracts[*].serviceName"))
                .doesNotContain("回線 " + itServiceKey, "企業の契約 " + itServiceKey);
        assertThat(readAll(mine(today, today, admin), "$.contracts[*]")).isEmpty();
        assertThat(mine(today, today.minusDays(1), alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theReportNeedsAKnownCompanyAndAValidPeriod() {
        assertThat(report(today, today, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(
                        "/api/customer-companies/" + UUID.randomUUID() + "/report?from=" + today + "&to=" + today,
                        admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(report(today, today.minusDays(1), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(report(today.minusDays(92), today, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(report(today.minusDays(91), today, admin)).hasStatusOk();
        LocalDate far = LocalDate.of(10000, 1, 1);
        assertThat(report(far, far, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mine(far, far, alice)).hasStatus(HttpStatus.BAD_REQUEST);
        LocalDate last = LocalDate.of(9999, 12, 31);
        assertThat(mine(last, last, alice)).hasStatusOk();
    }

    private static int number(MvcTestResult result, String path) {
        return JsonPath.<Integer>read(body(result), path);
    }

    private static List<Integer> numbers(MvcTestResult result, String path) {
        return JsonPath.read(body(result), path);
    }

    private MvcTestResult mine(LocalDate from, LocalDate to, RequestPostProcessor as) {
        return get("/api/customer-reports/mine?from=" + from + "&to=" + to, as);
    }

    private MvcTestResult report(LocalDate from, LocalDate to, RequestPostProcessor as) {
        return get("/api/customer-companies/" + company + "/report?from=" + from + "&to=" + to, as);
    }

    private String createType() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of("name", "故障", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String typeId) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "回線が遅い", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
