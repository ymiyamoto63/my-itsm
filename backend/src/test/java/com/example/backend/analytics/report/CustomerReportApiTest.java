package com.example.backend.analytics.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CustomerReportApiTest extends ApiTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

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
    @Requirement(
            id = "R69-0-294",
            value = "スタッフは顧客企業のレポートで、期間に効いている契約ごとに依頼の件数・解決・満足度・SLA を見られ、エージェントには担当するサービスの契約だけが出る")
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
    @Requirement(id = "R69-0-294")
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
    @Requirement(id = "R69-0-295", value = "お客様は自分に効く契約のレポートだけを見られ、顧客企業のレポートは見られない")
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
    @Requirement(id = "R69-0-296", value = "契約の稼働率は、その契約に届く障害のお知らせの期間を重なりを 1 度だけ数えて出し、目標に届いたときだけ達成とする")
    void theReportMeasuresTheAvailabilityOfEachContractFromTheOutagesThatReachIt() {
        LocalDate yesterday = today.minusDays(1);
        Instant midnight = yesterday.atStartOfDay(TOKYO).toInstant();
        String elsewhere =
                read(post("/api/organizations", Map.of("name", "停止しない拠点 " + UUID.randomUUID()), admin), "$.id");
        announce("OUTAGE", midnight.plus(Duration.ofHours(1)), midnight.plus(Duration.ofMinutes(90)), List.of());
        announce(
                "OUTAGE",
                midnight.plus(Duration.ofMinutes(75)),
                midnight.plus(Duration.ofMinutes(105)),
                List.of(Map.of("kind", "COMPANY", "id", company)));
        announce(
                "OUTAGE",
                midnight.plus(Duration.ofMinutes(80)),
                midnight.plus(Duration.ofMinutes(85)),
                List.of(Map.of("kind", "ORGANIZATION", "id", organization)));
        announce(
                "OUTAGE",
                midnight.plus(Duration.ofHours(5)),
                midnight.plus(Duration.ofHours(6)),
                List.of(Map.of("kind", "ORGANIZATION", "id", elsewhere)));
        announce("MAINTENANCE", midnight.plus(Duration.ofHours(8)), midnight.plus(Duration.ofHours(10)), List.of());
        announce("OUTAGE", midnight.minus(Duration.ofHours(1)), midnight.plus(Duration.ofSeconds(30)), List.of());

        MvcTestResult withoutTarget = report(yesterday, yesterday, admin);
        assertThat(number(withoutTarget, "$.contracts[0].availability.downtimeMinutes"))
                .isEqualTo(46);
        assertThat(decimal(withoutTarget, "$.contracts[0].availability.percent"))
                .isEqualTo(96.840);
        assertThat(JsonPath.<@Nullable Object>read(body(withoutTarget), "$.contracts[0].availability.target"))
                .isNull();
        assertThat(JsonPath.<@Nullable Object>read(body(withoutTarget), "$.contracts[0].availability.met"))
                .isNull();

        targetAvailability("99.9");
        MvcTestResult missed = report(yesterday, yesterday, admin);
        assertThat(decimal(missed, "$.contracts[0].availability.target")).isEqualTo(99.9);
        assertThat(JsonPath.<Boolean>read(body(missed), "$.contracts[0].availability.met"))
                .isFalse();
        assertThat(JsonPath.<List<Number>>read(
                                body(mine(yesterday, yesterday, alice)),
                                "$.contracts[?(@.serviceName == '回線 " + itServiceKey + "')].availability.percent")
                        .stream()
                        .map(Number::doubleValue))
                .containsExactly(96.840);

        targetAvailability("96.84");
        assertThat(JsonPath.<Boolean>read(body(report(yesterday, yesterday, admin)), "$.contracts[0].availability.met"))
                .isTrue();
        targetAvailability("96.841");
        assertThat(JsonPath.<Boolean>read(body(report(yesterday, yesterday, admin)), "$.contracts[0].availability.met"))
                .isFalse();
        assertThat(JsonPath.<@Nullable Object>read(
                        body(report(today.plusDays(1), today.plusDays(1), admin)), "$.contracts[0].availability"))
                .isNull();
    }

    @Test
    @Requirement(id = "R69-0-296")
    void anOutageForACompanyReachesItsContractEvenBeforeItHasOrganizations() {
        LocalDate yesterday = today.minusDays(1);
        Instant midnight = yesterday.atStartOfDay(TOKYO).toInstant();
        String bare =
                read(post("/api/customer-companies", Map.of("name", "拠点のない企業 " + UUID.randomUUID()), admin), "$.id");
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", serviceIdOf(itServiceKey), "companyId", bare, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        announce(
                "OUTAGE",
                midnight.plus(Duration.ofHours(1)),
                midnight.plus(Duration.ofMinutes(72)),
                List.of(Map.of("kind", "COMPANY", "id", bare)));

        MvcTestResult found =
                get("/api/customer-companies/" + bare + "/report?from=" + yesterday + "&to=" + yesterday, admin);

        assertThat(number(found, "$.contracts[0].availability.downtimeMinutes")).isEqualTo(12);
    }

    @Test
    @Requirement(id = "R69-0-295")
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

    private void announce(String tone, Instant startsAt, Instant endsAt, List<Map<String, String>> customers) {
        assertThat(post(
                        "/api/announcements",
                        Map.of(
                                "itServiceKey",
                                itServiceKey,
                                "customers",
                                customers,
                                "title",
                                tone + " " + startsAt,
                                "body",
                                "",
                                "tone",
                                tone,
                                "startsAt",
                                startsAt.toString(),
                                "endsAt",
                                endsAt.toString()),
                        admin))
                .hasStatus(HttpStatus.CREATED);
    }

    private void targetAvailability(String percent) {
        String plan =
                read(get("/api/service-catalog/" + serviceIdOf(itServiceKey) + "/offering", admin), "$.plans[0].id");
        assertThat(put(
                        "/api/service-plans/" + plan,
                        Map.of(
                                "name",
                                "標準",
                                "description",
                                "",
                                "optionIds",
                                List.of(),
                                "availabilityTarget",
                                new BigDecimal(percent)),
                        admin))
                .hasStatusOk();
    }

    private static double decimal(MvcTestResult result, String path) {
        return JsonPath.<Number>read(body(result), path).doubleValue();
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
