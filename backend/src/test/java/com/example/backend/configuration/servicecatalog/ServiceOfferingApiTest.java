package com.example.backend.configuration.servicecatalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.configuration.servicecatalog.domain.ServiceOffering;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionDraft;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ServiceOfferingApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String stamp = "";
    private String service = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("offering.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("offering.agent@example.com", "担当者", "AGENT");
        alice = signedIn("offering.alice@example.com", "アリス", "CUSTOMER");
        stamp = "プランのサービス" + RUNS.incrementAndGet() + "-" + System.nanoTime();
        service = createService(stamp, "TIER_2", admin);
    }

    @Test
    @Requirement(id = "R69-0-323", value = "新しいサービスはプラン「標準」1 つで始まり、プランとオプションはスタッフが見られ、お客様は見られない")
    void aNewServiceOffersAStandardPlanThatStaffCanSee() {
        assertThat(get(offeringOf(service), agent))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo(json.writeValueAsString(Map.of(
                        "plans",
                        List.of(withoutTarget(Map.of(
                                "id",
                                planIds(service).getFirst(),
                                "name",
                                "標準",
                                "description",
                                "",
                                "optionIds",
                                List.of()))),
                        "options",
                        List.of())));
        assertThat(get(offeringOf(service), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(offeringOf(service), anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get(offeringOf(UUID.randomUUID().toString()), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-324", value = "サービスの責任者と管理者はプランとオプションを足し、変えられ、プランにはオプションを含められ、その変更は監査ログに残る")
    void adminsAddPlansThatIncludeOptionsFromTheLowestToTheHighest() {
        String archive = option(service, "アーカイブ復元", "削除したメールを 1 年前まで戻す");
        String storage = option(service, "大容量", "");

        MvcTestResult added = post(
                "/api/service-catalog/" + service + "/plans",
                plan("プレミアム", "24 時間受付", List.of(storage, archive)),
                admin);

        assertThat(added).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(added, "$.plans[*].name")).containsExactly("標準", "プレミアム");
        assertThat(JsonPath.<List<String>>read(body(added), "$.plans[1].optionIds"))
                .containsExactly(archive, storage);
        assertThat(readAll(added, "$.options[*].name")).containsExactly("アーカイブ復元", "大容量");
        assertThat(JsonPath.<String>read(body(added), "$.plans[1].description")).isEqualTo("24 時間受付");
        assertThat(JsonPath.<String>read(body(added), "$.options[0].description"))
                .isEqualTo("削除したメールを 1 年前まで戻す");
        assertThat(post("/api/service-catalog/" + service + "/plans", plan("ゴールド", "", List.of()), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/service-catalog/" + service + "/options", optionBody("別", ""), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/service-catalog/" + UUID.randomUUID() + "/plans", plan("ゴールド", "", List.of()), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/service-catalog/" + UUID.randomUUID() + "/options", optionBody("別", ""), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-324")
    void adminsChangePlansAndOptions() {
        String archive = option(service, "アーカイブ復元", "");
        String premium = addPlan(service, "プレミアム", List.of(archive));

        MvcTestResult changed = put("/api/service-plans/" + premium, plan("ゴールド", "最上位", List.of()), admin);

        assertThat(changed).hasStatusOk();
        assertThat(readAll(changed, "$.plans[*].name")).containsExactly("標準", "ゴールド");
        assertThat(JsonPath.<List<String>>read(body(changed), "$.plans[1].optionIds"))
                .isEmpty();
        assertThat(readAll(
                        put("/api/service-options/" + archive, optionBody("復元", "1 年前まで"), admin),
                        "$.options[*].description"))
                .containsExactly("1 年前まで");
        assertThat(put("/api/service-plans/" + premium, plan("ゴールド", "", List.of()), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/service-options/" + archive, optionBody("復元", ""), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/service-plans/" + UUID.randomUUID(), plan("ゴールド", "", List.of()), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/service-options/" + UUID.randomUUID(), optionBody("復元", ""), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-326", value = "プランの稼働率の目標は、0% より大きく 100% 以下で、小数 3 桁まで")
    void plansTargetAnAvailabilityOfAtMostOneHundredPercentWithThreeDecimals() {
        String premium = addPlan(service, "プレミアム", List.of());

        MvcTestResult targeted = put("/api/service-plans/" + premium, targeted("プレミアム", "99.95"), admin);

        assertThat(targeted).hasStatusOk();
        assertThat(JsonPath.<Number>read(body(targeted), "$.plans[1].availabilityTarget")
                        .doubleValue())
                .isEqualTo(99.95);
        assertThat(JsonPath.<@Nullable Object>read(body(targeted), "$.plans[0].availabilityTarget"))
                .isNull();
        assertThat(put("/api/service-plans/" + premium, targeted("プレミアム", "100"), admin))
                .hasStatusOk();
        assertThat(put("/api/service-plans/" + premium, targeted("プレミアム", "0.001"), admin))
                .hasStatusOk();
        assertThat(put("/api/service-plans/" + premium, targeted("プレミアム", "0"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/service-plans/" + premium, targeted("プレミアム", "-1"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/service-plans/" + premium, targeted("プレミアム", "100.001"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/service-plans/" + premium, targeted("プレミアム", "99.9999"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/service-plans/" + premium, targeted("プレミアム", "99.9990"), admin))
                .hasStatusOk();
        assertThat(post("/api/service-catalog/" + service + "/plans", targeted("目標あり", "98"), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(put("/api/service-plans/" + premium, plan("プレミアム", "", List.of()), admin))
                .hasStatusOk();

        String log = body(get("/api/audit-log?area=SERVICES", admin));
        assertThat(changesOf(log, " / プレミアム"))
                .contains(
                        List.of(Map.of("field", "availabilityTarget", "before", "", "after", "99.950")),
                        List.of(Map.of("field", "availabilityTarget", "before", "99.999", "after", "")));
        assertThat(changesOf(log, " / 目標あり"))
                .containsExactly(List.of(
                        Map.of("field", "plan", "before", "", "after", "目標あり"),
                        Map.of("field", "availabilityTarget", "before", "", "after", "98.000")));
    }

    @Test
    @Requirement(
            id = "R69-0-327",
            value = "プランとオプションはサービスの中で名前が重ならず、プランは 10 件・オプションは 20 件までで、プランに含められるのはそのサービスのオプションだけ")
    void namesAreUniqueWithinAServiceAndPlansIncludeOnlyItsOwnOptions() {
        String other = createService(stamp + " 別", "TIER_2", admin);
        String foreign = option(other, "アーカイブ復元", "");
        String own = option(service, "アーカイブ復元", "");
        String premium = addPlan(service, "プレミアム", List.of());

        assertThat(post("/api/service-catalog/" + service + "/plans", plan("ぷれみあむ", "", List.of(foreign)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/service-plans/" + premium, plan("プレミアム", "", List.of(foreign)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/service-catalog/" + service + "/plans", plan("標準", "", List.of()), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/service-plans/" + premium, plan("標準", "", List.of()), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/service-catalog/" + service + "/options", optionBody("アーカイブ復元", ""), admin))
                .hasStatus(HttpStatus.CONFLICT);
        String storage = option(service, "Storage", "");
        assertThat(put("/api/service-options/" + storage, optionBody("ストレージ", ""), admin))
                .hasStatusOk();
        assertThat(put("/api/service-options/" + storage, optionBody("アーカイブ復元", ""), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/service-catalog/" + other + "/plans", plan("プレミアム", "", List.of(foreign)), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/service-catalog/" + service + "/plans", plan("", "", List.of(own)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/service-catalog/" + service + "/plans",
                        plan("あ".repeat(ServicePlanDraft.NAME_LIMIT + 1), "", List.of()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/service-catalog/" + service + "/plans",
                        plan("ゴールド", "あ".repeat(ServicePlanDraft.DESCRIPTION_LIMIT + 1), List.of()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/service-catalog/" + service + "/options", optionBody(" ", ""), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/service-catalog/" + service + "/options",
                        optionBody("い", "あ".repeat(ServiceOptionDraft.DESCRIPTION_LIMIT + 1)),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-325", value = "プランは下位から上位の順に並べ替えられ、並べ替えにはサービスのすべてのプランを 1 回ずつ挙げる")
    void adminsOrderThePlansFromTheLowestToTheHighest() {
        String standard = planIds(service).getFirst();
        String premium = addPlan(service, "プレミアム", List.of());
        String gold = addPlan(service, "ゴールド", List.of());

        assertThat(readAll(
                        put(orderOf(service), Map.of("planIds", List.of(premium, standard, gold)), admin),
                        "$.plans[*].name"))
                .containsExactly("プレミアム", "標準", "ゴールド");
        assertThat(readAll(get(offeringOf(service), agent), "$.plans[*].id")).containsExactly(premium, standard, gold);
        assertThat(put(orderOf(service), Map.of("planIds", List.of(premium, standard)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(orderOf(service), Map.of("planIds", List.of(premium, standard, standard)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(orderOf(service), Map.of("planIds", List.of(premium, standard, gold, gold)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        orderOf(service),
                        Map.of(
                                "planIds",
                                List.of(premium, standard, UUID.randomUUID().toString())),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(orderOf(service), Map.of("planIds", List.of(gold, standard, premium)), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(orderOf(UUID.randomUUID().toString()), Map.of("planIds", List.of()), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-328", value = "サービスの最後のプランと、プランが含むオプションは消せない")
    void theLastPlanAndOptionsInUseCannotBeDeleted() {
        String standard = planIds(service).getFirst();
        String archive = option(service, "アーカイブ復元", "");
        String premium = addPlan(service, "プレミアム", List.of(archive));

        assertThat(delete("/api/service-options/" + archive, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/service-plans/" + premium, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(delete("/api/service-plans/" + premium, admin), "$.plans[*].name"))
                .containsExactly("標準");
        assertThat(delete("/api/service-plans/" + premium, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/service-plans/" + standard, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/service-options/" + archive, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(delete("/api/service-options/" + archive, admin), "$.options[*].name"))
                .isEmpty();
        assertThat(delete("/api/service-options/" + archive, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-327")
    void aServiceHasAtMostTenPlansAndTwentyOptions() {
        IntStream.range(1, ServiceOffering.MAX_PLANS).forEach(n -> addPlan(service, "プラン" + n, List.of()));
        IntStream.range(0, ServiceOffering.MAX_OPTIONS).forEach(n -> option(service, "オプション" + n, ""));

        assertThat(post("/api/service-catalog/" + service + "/plans", plan("もう一つ", "", List.of()), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/service-catalog/" + service + "/options", optionBody("もう一つ", ""), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-324")
    void changesToPlansAndOptionsAreAudited() {
        String archive = option(service, "アーカイブ復元", "1 年前まで");
        String storage = option(service, "大容量", "");
        String premium = addPlan(service, "プレミアム", List.of(archive));
        String standard = planIds(service).getFirst();
        assertThat(put("/api/service-plans/" + premium, plan("ゴールド", "最上位", List.of(archive, storage)), admin))
                .hasStatusOk();
        assertThat(put("/api/service-plans/" + premium, plan("ゴールド", "最上位", List.of(archive, storage)), admin))
                .hasStatusOk();
        assertThat(put(orderOf(service), Map.of("planIds", List.of(premium, standard)), admin))
                .hasStatusOk();
        assertThat(put(orderOf(service), Map.of("planIds", List.of(premium, standard)), admin))
                .hasStatusOk();
        assertThat(put("/api/service-options/" + storage, optionBody("ストレージ", "1 TB"), admin))
                .hasStatusOk();
        assertThat(put("/api/service-options/" + storage, optionBody("ストレージ", "1 TB"), admin))
                .hasStatusOk();
        assertThat(delete("/api/service-plans/" + premium, admin)).hasStatusOk();
        assertThat(delete("/api/service-options/" + storage, admin)).hasStatusOk();

        String log = body(get("/api/audit-log?area=SERVICES", admin));
        assertThat(changesOf(log, " / アーカイブ復元"))
                .containsExactly(List.of(
                        Map.of("field", "option", "before", "", "after", "アーカイブ復元"),
                        Map.of("field", "description", "before", "", "after", "1 年前まで")));
        assertThat(changesOf(log, " / プレミアム"))
                .containsExactly(List.of(
                        Map.of("field", "plan", "before", "", "after", "プレミアム"),
                        Map.of("field", "options", "before", "", "after", "アーカイブ復元")));
        assertThat(changesOf(log, " / ゴールド"))
                .containsExactly(
                        List.of(Map.of("field", "plan", "before", "ゴールド", "after", "")),
                        List.of(
                                Map.of("field", "plan", "before", "プレミアム", "after", "ゴールド"),
                                Map.of("field", "description", "before", "", "after", "最上位"),
                                Map.of("field", "options", "before", "アーカイブ復元", "after", "アーカイブ復元、大容量")));
        assertThat(changesOf(log, ""))
                .containsExactly(
                        List.of(Map.of("field", "planOrder", "before", "標準 < ゴールド", "after", "ゴールド < 標準")),
                        List.of(Map.of("field", "tier", "before", "TIER_3", "after", "TIER_2")));
        assertThat(changesOf(log, " / ストレージ"))
                .containsExactly(
                        List.of(Map.of("field", "option", "before", "ストレージ", "after", "")),
                        List.of(
                                Map.of("field", "option", "before", "大容量", "after", "ストレージ"),
                                Map.of("field", "description", "before", "", "after", "1 TB")));
        assertThat(JsonPath.<List<String>>read(log, "$.entries[?(@.subject == '" + stamp + " / ゴールド')].action"))
                .containsOnly("SERVICE_CHANGED");
    }

    private List<List<Map<String, String>>> changesOf(String log, String suffix) {
        return JsonPath.read(log, "$.entries[?(@.subject == '" + stamp + suffix + "')].changes");
    }

    private static String offeringOf(String service) {
        return "/api/service-catalog/" + service + "/offering";
    }

    private static String orderOf(String service) {
        return "/api/service-catalog/" + service + "/plan-order";
    }

    private List<String> planIds(String service) {
        return readAll(get(offeringOf(service), admin), "$.plans[*].id");
    }

    private String addPlan(String service, String name, List<String> options) {
        MvcTestResult added = post("/api/service-catalog/" + service + "/plans", plan(name, "", options), admin);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        return JsonPath.<List<String>>read(body(added), "$.plans[?(@.name == '" + name + "')].id")
                .getFirst();
    }

    private String option(String service, String name, String description) {
        MvcTestResult added =
                post("/api/service-catalog/" + service + "/options", optionBody(name, description), admin);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        return JsonPath.<List<String>>read(body(added), "$.options[?(@.name == '" + name + "')].id")
                .getFirst();
    }

    private static Map<String, Object> plan(String name, String description, List<String> options) {
        return Map.of("name", name, "description", description, "optionIds", options);
    }

    private static Map<String, @Nullable Object> withoutTarget(Map<String, Object> plan) {
        Map<String, @Nullable Object> withNull = new HashMap<>(plan);
        withNull.put("availabilityTarget", null);
        return withNull;
    }

    private static Map<String, Object> targeted(String name, String percent) {
        return Map.of(
                "name", name, "description", "", "optionIds", List.of(), "availabilityTarget", new BigDecimal(percent));
    }

    private static Map<String, String> optionBody(String name, String description) {
        return Map.of("name", name, "description", description);
    }
}
