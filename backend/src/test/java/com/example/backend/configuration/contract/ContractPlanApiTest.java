package com.example.backend.configuration.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ContractPlanApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String aliceEmail = "";
    private String stamp = "";
    private String company = "";
    private String service = "";
    private String standard = "";
    private String archive = "";
    private String storage = "";
    private String premium = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("contract-plan.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("contract-plan.agent@example.com", "担当者", "AGENT");
        aliceEmail = "contract-plan.alice" + System.nanoTime() + "@example.com";
        alice = signedIn(aliceEmail, "アリス", "CUSTOMER");
        stamp = "契約のプラン" + RUNS.incrementAndGet() + "-" + System.nanoTime();
        company = read(post("/api/customer-companies", Map.of("name", stamp + " 商事"), admin), "$.id");
        service = read(
                post("/api/services", Map.of("name", stamp + " メール", "description", "", "tier", "TIER_2"), admin),
                "$.id");
        standard = readAll(get("/api/services/" + service + "/offering", admin), "$.plans[*].id")
                .getFirst();
        archive = option("アーカイブ復元");
        storage = option("大容量");
        MvcTestResult added = post(
                "/api/services/" + service + "/plans",
                Map.of("name", "プレミアム", "description", "24 時間", "optionIds", List.of(archive)),
                admin);
        premium = JsonPath.<List<String>>read(body(added), "$.plans[?(@.name == 'プレミアム')].id")
                .getFirst();
    }

    @Test
    void aContractChoosesTheLowestPlanUnlessTheAdminChoosesOne() {
        assertThat(create(Map.of()))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(
                        Map.of("plan", Map.of("id", standard, "name", "標準", "description", ""), "options", List.of())));

        MvcTestResult chosen = create(Map.of("planId", premium, "optionIds", List.of(storage, archive)));

        assertThat(chosen)
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "plan",
                        Map.of("id", premium, "name", "プレミアム", "description", "24 時間"),
                        "options",
                        List.of(
                                Map.of("id", archive, "name", "アーカイブ復元", "description", "", "added", true),
                                Map.of("id", storage, "name", "大容量", "description", "", "added", true)))));
        assertThat(JsonPath.<List<Boolean>>read(body(create(Map.of("planId", premium))), "$.options[*].added"))
                .containsExactly(false);
    }

    @Test
    void adminsChangeThePlanAndOptionsOfAContract() {
        String id = read(create(Map.of()), "$.id");

        MvcTestResult changed = put(termsOf(id), terms(premium, List.of(storage)), admin);

        assertThat(changed).hasStatusOk();
        assertThat(JsonPath.<String>read(body(changed), "$.plan.name")).isEqualTo("プレミアム");
        assertThat(readAll(changed, "$.options[*].name")).containsExactly("アーカイブ復元", "大容量");
        assertThat(JsonPath.<List<Boolean>>read(body(changed), "$.options[*].added"))
                .containsExactly(false, true);
        assertThat(readAll(get("/api/customer-companies/" + company + "/contracts", admin), "$[*].plan.name"))
                .containsExactly("プレミアム");
        assertThat(readAll(put(termsOf(id), terms(standard, List.of()), admin), "$.options[*].id"))
                .isEmpty();
        assertThat(put(termsOf(id), terms(standard, List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(termsOf(id), terms(standard, List.of()), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(termsOf(UUID.randomUUID().toString()), terms(standard, List.of()), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(termsOf(id), Map.of("optionIds", List.of()), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(termsOf(id), Map.of("planId", standard), admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aContractChoosesOnlyThePlanAndOptionsOfItsService() {
        String other = read(
                post("/api/services", Map.of("name", stamp + " 別", "description", "", "tier", "TIER_2"), admin),
                "$.id");
        String otherPlan = readAll(get("/api/services/" + other + "/offering", admin), "$.plans[*].id")
                .getFirst();
        String otherOption = JsonPath.<List<String>>read(
                        body(post(
                                "/api/services/" + other + "/options",
                                Map.of("name", "別のオプション", "description", ""),
                                admin)),
                        "$.options[*].id")
                .getFirst();
        String id = read(create(Map.of()), "$.id");

        assertThat(create(Map.of("planId", otherPlan))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(Map.of("optionIds", List.of(otherOption)))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create(Map.of("planId", UUID.randomUUID().toString()))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(termsOf(id), terms(otherPlan, List.of()), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(termsOf(id), terms(standard, List.of(otherOption)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void plansAndOptionsChosenByAContractCannotBeDeleted() {
        String id = read(create(Map.of("planId", premium, "optionIds", List.of(storage))), "$.id");

        assertThat(delete("/api/service-plans/" + premium, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/service-options/" + storage, admin)).hasStatus(HttpStatus.CONFLICT);

        assertThat(put(termsOf(id), terms(standard, List.of()), admin)).hasStatusOk();
        assertThat(delete("/api/service-plans/" + premium, admin)).hasStatusOk();
        assertThat(delete("/api/service-options/" + storage, admin)).hasStatusOk();
        assertThat(delete("/api/services/" + service, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/contracts/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void customersSeeThePlanAndOptionsOfTheirContracts() {
        String branch =
                read(post("/api/organizations", Map.of("name", stamp + " 本社", "companyId", company), admin), "$.id");
        assertThat(post("/api/organizations/" + branch + "/members", Map.of("email", aliceEmail), admin))
                .hasStatus(HttpStatus.CREATED);
        var _ = read(create(Map.of("planId", premium, "optionIds", List.of(storage))), "$.id");

        MvcTestResult mine = get("/api/contracts/mine", alice);

        assertThat(readAll(mine, "$[?(@.service.id == '%s')].plan.name".formatted(service)))
                .containsExactly("プレミアム");
        assertThat(readAll(mine, "$[?(@.service.id == '%s')].options[*].name".formatted(service)))
                .containsExactly("アーカイブ復元", "大容量");
    }

    @Test
    void changesToThePlanAndOptionsOfAContractAreAudited() {
        String id = read(create(Map.of("optionIds", List.of(storage))), "$.id");
        assertThat(put(termsOf(id), terms(premium, List.of(archive, storage)), admin))
                .hasStatusOk();
        assertThat(put(termsOf(id), terms(premium, List.of(archive, storage)), admin))
                .hasStatusOk();

        List<Map<String, Object>> entries = JsonPath.read(
                body(get("/api/audit-log?area=SERVICES", admin)),
                "$.entries[?(@.subject == '" + stamp + " メール / " + stamp + " 商事')]['action','changes']");
        assertThat(entries)
                .containsExactly(
                        Map.of(
                                "action",
                                "CONTRACT_CHANGED",
                                "changes",
                                List.of(
                                        change("plan", "標準", "プレミアム"),
                                        change("contractOptions", "大容量", "アーカイブ復元、大容量"))),
                        Map.of(
                                "action",
                                "CONTRACT_CREATED",
                                "changes",
                                List.of(
                                        change("contractPeriod", "", "2026-04-01 〜 "),
                                        change("plan", "", "標準"),
                                        change("contractOptions", "", "大容量"))));
    }

    private static Map<String, String> change(String field, String before, String after) {
        return Map.of("field", field, "before", before, "after", after);
    }

    private String option(String name) {
        return JsonPath.<List<String>>read(
                        body(post(
                                "/api/services/" + service + "/options",
                                Map.of("name", name, "description", ""),
                                admin)),
                        "$.options[?(@.name == '" + name + "')].id")
                .getFirst();
    }

    private MvcTestResult create(Map<String, Object> terms) {
        Map<String, Object> body = new HashMap<>(terms);
        body.put("serviceId", service);
        body.put("companyId", company);
        body.put("startsOn", "2026-04-01");
        return post("/api/contracts", body, admin);
    }

    private static String termsOf(String contract) {
        return "/api/contracts/" + contract + "/terms";
    }

    private static Map<String, Object> terms(String plan, List<String> options) {
        return Map.of("planId", plan, "optionIds", options);
    }
}
