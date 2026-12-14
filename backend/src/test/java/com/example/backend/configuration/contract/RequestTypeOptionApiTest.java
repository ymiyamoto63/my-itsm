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

class RequestTypeOptionApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private int run;
    private String desk = "";
    private String service = "";
    private String standard = "";
    private String archive = "";
    private String restoreType = "";
    private String plainType = "";
    private String contract = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet();
        admin = signedIn("type-option.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("type-option.agent@example.com", "担当者", "AGENT");
        customer = signedIn(customerEmail(), "オプション 太郎", "CUSTOMER");
        desk = "TO" + run;
        assertThat(post("/api/services", Map.of("key", desk, "name", "窓口 " + desk, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        service = serviceIdOf(desk);
        standard = read(get("/api/service-catalog/" + service + "/offering", admin), "$.plans[0].id");
        archive = read(
                post(
                        "/api/service-catalog/" + service + "/options",
                        Map.of("name", "アーカイブ復元", "description", ""),
                        admin),
                "$.options[0].id");
        restoreType = type("メールの復元");
        plainType = type("メールの相談");
        assertThat(read(assign(restoreType, archive, admin), "$.option.id")).isEqualTo(archive);
        String organization = read(post("/api/organizations", Map.of("name", "契約先 " + desk), admin), "$.id");
        assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", customerEmail()), admin))
                .hasStatus(HttpStatus.CREATED);
        contract = read(
                post(
                        "/api/contracts",
                        Map.of("serviceId", service, "organizationId", organization, "startsOn", "2000-01-01"),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-318", value = "サービスの責任者と管理者は、リクエストタイプにそのサービスのオプションを必要なオプションとして決められ、変更は監査ログに残る")
    void anAdminMakesARequestTypeNeedAnOptionOfItsService() {
        assertThat(get(optionPath(restoreType), agent))
                .bodyJson()
                .isStrictlyEqualTo(json.writeValueAsString(Map.of("option", Map.of("id", archive, "name", "アーカイブ復元"))));
        assertThat(get(optionPath(plainType), agent))
                .bodyJson()
                .extractingPath("$.option")
                .isNull();

        String other = createService("別 " + desk, "TIER_2", admin);
        String foreign = read(
                post("/api/service-catalog/" + other + "/options", Map.of("name", "別のオプション", "description", ""), admin),
                "$.options[0].id");
        assertThat(assign(plainType, foreign, admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(assign(plainType, UUID.randomUUID().toString(), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(assign(plainType, archive, agent)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(assign(restoreType, null, admin))
                .bodyJson()
                .extractingPath("$.option")
                .isNull();
    }

    @Test
    @Requirement(id = "R69-0-317")
    void aRequestTypeThatNeedsAnOptionKeepsTheOptionFromBeingDeleted() {
        assertThat(delete("/api/service-options/" + archive, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(assign(restoreType, null, admin)).hasStatusOk();
        assertThat(delete("/api/service-options/" + archive, admin)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-318")
    void theChangeOfTheNeededOptionIsAudited() {
        assertThat(assign(restoreType, null, admin)).hasStatusOk();

        List<Map<String, String>> changes = JsonPath.read(
                body(get("/api/audit-log?area=SERVICES", admin)),
                "$.entries[?(@.subject == '" + desk + " / メールの復元')].changes[?(@.field == 'requiredOption')]");
        assertThat(changes)
                .containsExactly(
                        Map.of("field", "requiredOption", "before", "アーカイブ復元", "after", ""),
                        Map.of("field", "requiredOption", "before", "", "after", "アーカイブ復元"));
    }

    @Test
    @Requirement(id = "R69-0-319", value = "契約に限るサービスでは、必要なオプションのあるリクエストタイプは、契約でそのオプションを使えるお客様にだけ出て、依頼を出せる")
    void aContractedPortalOffersARequestTypeOnlyToCustomersWithItsOption() {
        limitToContracts();

        assertThat(readAll(get(typesPath(), customer), "$[*].id")).containsExactly(plainType);
        assertThat(get(typesPath() + "/" + restoreType, customer)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(restoreType)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get(typesPath(), agent), "$[*].id")).contains(plainType, restoreType);

        assertThat(put(terms(), Map.of("planId", standard, "optionIds", List.of(archive)), admin))
                .hasStatusOk();

        assertThat(readAll(get(typesPath(), customer), "$[*].id")).containsExactlyInAnyOrder(plainType, restoreType);
        assertThat(submit(restoreType)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-319")
    void anOptionThePlanIncludesOpensTheRequestType() {
        limitToContracts();
        String premium = JsonPath.<List<String>>read(
                        body(post(
                                "/api/service-catalog/" + service + "/plans",
                                Map.of("name", "プレミアム", "description", "", "optionIds", List.of(archive)),
                                admin)),
                        "$.plans[?(@.name == 'プレミアム')].id")
                .getFirst();

        assertThat(put(terms(), Map.of("planId", premium, "optionIds", List.of()), admin))
                .hasStatusOk();

        assertThat(readAll(get(typesPath(), customer), "$[*].id")).containsExactlyInAnyOrder(plainType, restoreType);
    }

    @Test
    void theServiceOfThisAppOffersARequestTypeThatNeedsAnOptionToEveryone() {
        assertThat(readAll(get(typesPath(), customer), "$[*].id")).containsExactlyInAnyOrder(plainType, restoreType);
        assertThat(submit(restoreType)).hasStatus(HttpStatus.CREATED);
    }

    private void limitToContracts() {
        requireContracts(desk);
    }

    private String terms() {
        return "/api/contracts/" + contract + "/terms";
    }

    private String customerEmail() {
        return "type-option" + run + ".customer@example.com";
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
        return "/api/services/" + desk + "/request-types";
    }

    private String optionPath(String type) {
        return typesPath() + "/" + type + "/option";
    }

    private MvcTestResult assign(String type, @Nullable String optionId, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("optionId", optionId);
        return put(optionPath(type), body, as);
    }

    private MvcTestResult submit(String type) {
        return post(
                "/api/services/" + desk + "/requests",
                Map.of("requestTypeId", type, "summary", "メールが消えた", "details", "", "answers", Map.of()),
                customer);
    }
}
