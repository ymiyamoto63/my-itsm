package com.example.backend.configuration.asset;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.configuration.asset.domain.AssetDraft;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AssetImportApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private String run = "";
    private String typeName = "";
    private String organization = "";
    private String company = "";
    private String aliceEmail = "";
    private String bobEmail = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "-" + UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("asset-import.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("asset-import.agent@example.com", "担当者", "AGENT");
        aliceEmail = "asset-import" + run + ".alice@example.com";
        bobEmail = "asset-import" + run + ".bob@example.com";
        signedIn(aliceEmail, "アリス", "CUSTOMER");
        signedIn(bobEmail, "ボブ", "CUSTOMER");
        typeName = "ルーター " + run;
        assertThat(post("/api/asset-types", Map.of("name", typeName, "attributes", List.of("型番", "設置場所")), admin))
                .hasStatus(HttpStatus.CREATED);
        organization = "取り込みの拠点 " + run;
        String organizationId = read(post("/api/organizations", Map.of("name", organization), admin), "$.id");
        assertThat(post("/api/organizations/" + organizationId + "/members", Map.of("email", aliceEmail), admin))
                .hasStatus(HttpStatus.CREATED);
        company = jdbc.sql("SELECT c.name FROM customer_companies c JOIN organizations o ON o.company_id = c.id"
                        + " WHERE o.id = :id::uuid")
                .param("id", organizationId)
                .query(String.class)
                .single();
    }

    @Test
    @Requirement(id = "R69-0-310", value = "資産の取り込みは、行ごとの問題をすべて返し、1 行でも問題があれば何も保存しない")
    void aCheckReportsEveryRowThatCannotBeImportedAndSavesNothing() {
        List<Map<String, Object>> rows = List.of(
                row("RT-1", "", company, "", Map.of("型番", "X1")),
                row("RT-2", aliceEmail, "", organization, Map.of()),
                row("", "", "", "", Map.of()),
                row("あ".repeat(101), "", "", "", Map.of()),
                row("RT-3", "", company, organization, Map.of()),
                row("RT-4", "", "無い企業 " + run, "", Map.of()),
                row("RT-5", "", "", "", Map.of("色", "黒")),
                row("RT-6", "", "", "", Map.of("型番", "あ".repeat(201))),
                row("RT-7", "nobody" + run + "@example.com", "", "", Map.of()),
                row("RT-8", bobEmail, "", organization, Map.of()),
                row("rt-1", "", company, "", Map.of()),
                Map.of(
                        "type", "無い種類 " + run,
                        "name", "RT-9",
                        "owner", "",
                        "company", "",
                        "organization", "",
                        "attributes", Map.of()));

        MvcTestResult checked = post("/api/assets/import/check", Map.of("rows", rows), admin);

        assertThat(checked).hasStatusOk();
        assertThat(JsonPath.<Integer>read(body(checked), "$.rows")).isEqualTo(12);
        assertThat(JsonPath.<Integer>read(body(checked), "$.imported")).isZero();
        assertThat(JsonPath.<List<Integer>>read(body(checked), "$.problems[*].row"))
                .containsExactly(3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        assertThat(readAll(checked, "$.problems[*].problem"))
                .containsExactly(
                        "NAME_MISSING",
                        "NAME_TOO_LONG",
                        "TWO_CUSTOMERS",
                        "UNKNOWN_CUSTOMER",
                        "UNKNOWN_ATTRIBUTE",
                        "VALUE_TOO_LONG",
                        "UNKNOWN_OWNER",
                        "OWNER_OUTSIDE_CUSTOMER",
                        "DUPLICATE_IN_FILE",
                        "UNKNOWN_TYPE");
        assertThat(post("/api/assets/import", Map.of("rows", rows), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.imported")
                .isEqualTo(0);
        assertThat(readAll(get("/api/assets?q=RT-", admin), "$[?(@.type.name == '" + typeName + "')].name"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-310")
    void namesAndValuesAtTheLimitPassAndAnAgentInNoDepartmentNamesNoCustomer() {
        List<Map<String, Object>> rows = List.of(
                row(run + "名".repeat(AssetDraft.NAME_LIMIT - run.length()), "", "", "", Map.of()),
                row("RT-1", "", "", "", Map.of("型番", "値".repeat(AssetDraft.VALUE_LIMIT))),
                row("RT-2", bobEmail, "", "", Map.of()));

        assertThat(readAll(post("/api/assets/import/check", Map.of("rows", rows), admin), "$.problems[*]"))
                .isEmpty();
        String loner = "asset-import" + run + ".loner@example.com";
        RequestPostProcessor unassigned = signedIn(loner, "どこにも属さない担当者", "AGENT");
        jdbc.sql("DELETE FROM department_members WHERE user_id = (SELECT id FROM users WHERE email = :email)")
                .param("email", loner)
                .update();
        assertThat(readAll(post("/api/assets/import/check", Map.of("rows", rows), unassigned), "$.problems[*].problem"))
                .containsExactly("UNKNOWN_OWNER");
    }

    @Test
    @Requirement(id = "R69-0-310")
    void anImportWithoutProblemsSavesEveryRowAndLaterImportsSeeTheNamesAsTaken() {
        List<Map<String, Object>> rows = List.of(
                row("RT-1", "", company, "", Map.of("型番", "X1", "設置場所", " 本社 ")),
                row("RT-1", aliceEmail, "", organization, Map.of()),
                row("RT-1", "asset-import.agent@example.com", "", "", Map.of()));

        MvcTestResult imported = post("/api/assets/import", Map.of("rows", rows), admin);

        assertThat(imported).hasStatusOk();
        assertThat(JsonPath.<Integer>read(body(imported), "$.imported")).isEqualTo(3);
        assertThat(readAll(imported, "$.problems[*]")).isEmpty();
        MvcTestResult found = get("/api/assets?q=RT-1", admin);
        assertThat(readAll(found, "$[?(@.type.name == '" + typeName + "')].customer.name"))
                .containsExactlyInAnyOrder(company, organization);
        assertThat(readAll(
                        found,
                        "$[?(@.type.name == '" + typeName + "' && @.customer.name == '" + company
                                + "')].attributes[*].value"))
                .containsExactly("X1", "本社");
        assertThat(readAll(found, "$[?(@.type.name == '" + typeName + "')].owner.displayName"))
                .containsExactlyInAnyOrder("アリス", "担当者");

        MvcTestResult again = post(
                "/api/assets/import/check",
                Map.of(
                        "rows",
                        List.of(
                                row(" rt-1 ", "", company.toUpperCase(java.util.Locale.ROOT), "", Map.of()),
                                row("RT-1", "", "", organization, Map.of()),
                                row("RT-1", "", "", "", Map.of()))),
                admin);
        assertThat(readAll(again, "$.problems[*].problem")).containsExactly("NAME_TAKEN", "NAME_TAKEN", "NAME_TAKEN");
    }

    @Test
    @Requirement(id = "R69-0-311", value = "資産を取り込めるのはスタッフだけで、1 回に 1000 行まで")
    void onlyStaffImportAndAnImportHasAtMostAThousandRows() {
        RequestPostProcessor alice = signedIn(aliceEmail, "アリス", "CUSTOMER");
        List<Map<String, Object>> one = List.of(row("RT-1", "", "", "", Map.of()));
        assertThat(post("/api/assets/import/check", Map.of("rows", one), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/assets/import", Map.of("rows", one), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/assets/import/check", Map.of("rows", one), agent)).hasStatusOk();

        List<Map<String, Object>> thousand = IntStream.rangeClosed(1, 1_000)
                .mapToObj(index -> row("RT-" + index, "", "", "", Map.of()))
                .toList();
        assertThat(JsonPath.<Integer>read(
                        body(post("/api/assets/import/check", Map.of("rows", thousand), admin)), "$.rows"))
                .isEqualTo(1_000);
        List<Map<String, Object>> tooMany = IntStream.rangeClosed(1, 1_001)
                .mapToObj(index -> row("RT-" + index, "", "", "", Map.of()))
                .toList();
        assertThat(post("/api/assets/import/check", Map.of("rows", tooMany), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private Map<String, Object> row(
            String name, String owner, String company, String organization, Map<String, String> attributes) {
        return Map.of(
                "type",
                typeName,
                "name",
                name,
                "owner",
                owner,
                "company",
                company,
                "organization",
                organization,
                "attributes",
                attributes);
    }
}
