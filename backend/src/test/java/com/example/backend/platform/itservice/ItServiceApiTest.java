package com.example.backend.platform.itservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.itservice.domain.RequestTypeDraft;
import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ItServiceApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;

    @BeforeEach
    void signIn() {
        admin = signedIn("itservice.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("itservice.agent@example.com", "担当者", "AGENT");
    }

    @Test
    @Requirement(id = "R69-0-177")
    void adminCreatesAndListsItServices() {
        String key = newKey();

        assertThat(post("/api/services", itService(key, "IT サポート"), admin))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/api/services/" + key);
        assertThat(mvc.get().uri("/api/services").with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.key == '" + key + "')].name")
                .asArray()
                .containsExactly("IT サポート");
        assertThat(put(
                        "/api/services/" + key,
                        Map.of("name", "IT サービス", "description", "改名", "repliesNeedApproval", false),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("IT サービス");
        assertThat(mvc.get().uri("/api/services/" + key).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.description")
                .isEqualTo("改名");
    }

    @Test
    @Requirement(id = "R69-0-177")
    void onlyAdminsChangeItServices() {
        String key = newKey();

        assertThat(post("/api/services", itService(key, "x"), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/services/" + key).with(admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-178", value = "サービスのキーは英大文字で書き、ほかのサービスと重ならない")
    void itServiceKeyMustBeUppercaseAndUnique() {
        String key = newKey();

        assertThat(post("/api/services", itService("it", "x"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services", itService(key, "x"), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/services", itService(key, "y"), admin)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    @Requirement(id = "R69-0-400", value = "サービスのキーは、英大文字で始まり英大文字と数字だけの 2 文字から 10 文字でなければ拒まれる")
    void itServiceKeyMustBeTwoToTenUppercaseLettersOrDigitsStartingWithALetter() {
        String stamp = "000000000" + Long.toString(System.nanoTime(), 36).toUpperCase(Locale.ROOT);
        String longest = "L" + stamp.substring(stamp.length() - 9);
        String shortest = unusedTwoCharacterKey();

        assertThat(longest).hasSize(10);
        assertThat(post("/api/services", itService("T", "1 文字"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services", itService(longest + "A", "11 文字"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services", itService("1" + shortest, "数字で始まる"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services", itService(shortest.charAt(0) + "-" + shortest.charAt(1), "記号"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services", itService(shortest.toLowerCase(Locale.ROOT), "小文字"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/services", itService(shortest, "2 文字"), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/services", itService(longest, "10 文字"), admin)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void missingFieldsAreRejected() {
        assertThat(post("/api/services", Map.of("key", newKey()), admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-182", value = "責任者と管理者はリクエストタイプの入力項目を足し、並べ替え、外せ、リクエストタイプは作った順に並ぶ")
    void requestTypeFieldsCanBeAddedReorderedAndRemoved() {
        String key = createItService();
        String types = "/api/services/" + key + "/request-types";

        MvcTestResult created = post(
                types,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(null, "理由", "LONG_TEXT", List.of()),
                                field(null, "システム", "SELECT", List.of("メール", "Wiki")))),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        String reasonId = read(created, "$.fields[0].id");
        String systemId = read(created, "$.fields[1].id");
        assertThat(mvc.get().uri(types + "/" + id).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.fields[*].label")
                .asArray()
                .containsExactly("理由", "システム");

        MvcTestResult updated = put(
                types + "/" + id,
                requestType(
                        "アカウント申請",
                        List.of(
                                field(systemId, "対象システム", "SELECT", List.of("メール")),
                                field(null, "期限", "SHORT_TEXT", List.of()))),
                admin);

        assertThat(updated).hasStatusOk();
        assertThat(updated)
                .bodyJson()
                .extractingPath("$.fields[*].label")
                .asArray()
                .containsExactly("対象システム", "期限");
        assertThat(updated).bodyJson().extractingPath("$.fields[0].id").isEqualTo(systemId);
        assertThat(updated)
                .bodyJson()
                .extractingPath("$.fields[*].id")
                .asArray()
                .doesNotContain(reasonId);

        assertThat(mvc.delete().uri(types + "/" + id).with(admin).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(types + "/" + id).with(admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-182")
    void requestTypesAreListedInCreationOrder() {
        String key = createItService();
        String types = "/api/services/" + key + "/request-types";
        post(types, requestType("B の依頼", List.of()), admin);
        post(types, requestType("A の依頼", List.of()), admin);

        assertThat(mvc.get().uri(types).with(agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].name")
                .asArray()
                .containsExactly("B の依頼", "A の依頼");
    }

    @Test
    @Requirement(id = "R69-0-184", value = "リクエストタイプには 50 文字までのグループを付けられ、グループの変更は監査ログに残る")
    void requestTypesCarryAGroupAndItsChangeIsAudited() {
        String key = createItService();
        String types = "/api/services/" + key + "/request-types";
        String id = read(post(types, grouped("PC の故障", " ハードウェア "), admin), "$.id");
        post(types, requestType("相談", List.of()), admin);

        assertThat(readAll(get(types, agent), "$[*].group")).containsExactly("ハードウェア", "");
        assertThat(post(types, grouped("長い", "あ".repeat(RequestTypeDraft.GROUP_LIMIT + 1)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(types + "/" + id, grouped("PC の故障", "あ".repeat(RequestTypeDraft.GROUP_LIMIT)), admin))
                .hasStatusOk();
        assertThat(put(types + "/" + id, grouped("PC の故障", "機器"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.group")
                .isEqualTo("機器");

        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=SERVICES", admin)),
                        "$.entries[?(@.subject == '" + key
                                + " / PC の故障' && @.action == 'REQUEST_TYPE_CHANGED')].changes[0]"))
                .containsExactly(
                        Map.of("field", "group", "before", "あ".repeat(RequestTypeDraft.GROUP_LIMIT), "after", "機器"),
                        Map.of(
                                "field",
                                "group",
                                "before",
                                "ハードウェア",
                                "after",
                                "あ".repeat(RequestTypeDraft.GROUP_LIMIT)));
    }

    @Test
    @Requirement(id = "R69-0-183")
    void selectFieldNeedsOptions() {
        String key = createItService();

        assertThat(post(
                        "/api/services/" + key + "/request-types",
                        requestType("x", List.of(field(null, "種類", "SELECT", List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-183", value = "リクエストタイプの名前はサービスの中で重ならず、入力項目は 30 個までで、選択の項目には選択肢が要る")
    void duplicateRequestTypeNameConflicts() {
        String key = createItService();
        String types = "/api/services/" + key + "/request-types";

        assertThat(post(types, requestType("同じ名前", List.of()), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(post(types, requestType("同じ名前", List.of()), admin)).hasStatus(HttpStatus.CONFLICT);

        String other = read(post(types, requestType("別の名前", List.of()), admin), "$.id");
        assertThat(put(types + "/" + other, requestType("同じ名前", List.of()), admin))
                .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    @Requirement(id = "R69-0-401", value = "リクエストタイプの項目は、ほかのリクエストタイプに使い回せない")
    void aFieldOfOneRequestTypeCannotBeUsedInAnother() {
        String key = createItService();
        String types = "/api/services/" + key + "/request-types";
        MvcTestResult first =
                post(types, requestType("アカウント申請", List.of(field(null, "理由", "LONG_TEXT", List.of()))), admin);
        String firstId = read(first, "$.id");
        String reasonId = read(first, "$.fields[0].id");
        String secondId = read(
                post(types, requestType("権限の申請", List.of(field(null, "対象", "SHORT_TEXT", List.of()))), admin), "$.id");

        assertThat(post(types, requestType("パスワードの再設定", List.of(field(reasonId, "理由", "LONG_TEXT", List.of()))), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        types + "/" + secondId,
                        requestType("権限の申請", List.of(field(reasonId, "理由", "LONG_TEXT", List.of()))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get(types + "/" + secondId, agent), "$.fields[*].label"))
                .containsExactly("対象");
        assertThat(readAll(get(types + "/" + firstId, agent), "$.fields[*].id")).containsExactly(reasonId);
        assertThat(readAll(get(types, agent), "$[*].name")).containsExactly("アカウント申請", "権限の申請");
    }

    @Test
    @Requirement(id = "R69-0-180")
    void agentsCannotChangeRequestTypes() {
        String key = createItService();

        assertThat(post("/api/services/" + key + "/request-types", requestType("x", List.of()), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-189", value = "サービスのポータルにはあいさつ・色・アイコンを決められ、あいさつは 1000 文字まで、色とアイコンは用意したものから選ぶ")
    void adminSetsThePortalGreetingColorAndIconWithoutTouchingTheDetails() {
        String key = createItService();

        assertThat(read(get("/api/services/" + key, agent), "$.portal.color")).isEqualTo("BLUE");
        assertThat(read(get("/api/services/" + key, agent), "$.portal.icon")).isEqualTo("HEADSET");
        assertThat(read(get("/api/services/" + key, agent), "$.portal.greeting"))
                .isEmpty();
        MvcTestResult updated = put(
                "/api/services/" + key + "/portal",
                Map.of("greeting", " 困ったらここから ", "color", "TEAL", "icon", "CLOUD"),
                admin);
        assertThat(read(updated, "$.portal.greeting")).isEqualTo("困ったらここから");
        assertThat(read(updated, "$.name")).isEqualTo("テスト");
        assertThat(put(
                        "/api/services/" + key,
                        Map.of("name", "改名", "description", "", "repliesNeedApproval", false),
                        admin))
                .hasStatusOk();
        assertThat(read(get("/api/services/" + key, agent), "$.portal.color")).isEqualTo("TEAL");
        assertThat(read(get("/api/services/" + key, agent), "$.portal.icon")).isEqualTo("CLOUD");
        assertThat(put(
                        "/api/services/" + key + "/portal",
                        Map.of("greeting", "", "color", "TEAL", "icon", "ROCKET"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        "/api/services/" + key + "/portal",
                        Map.of("greeting", "", "color", "BLACK", "icon", "HEADSET"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        "/api/services/" + key + "/portal",
                        Map.of("greeting", "あ".repeat(1001), "color", "TEAL", "icon", "HEADSET"),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        "/api/services/" + key + "/portal",
                        Map.of("greeting", "", "color", "TEAL", "icon", "HEADSET"),
                        agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/services/NOPE/portal", Map.of("greeting", "", "color", "TEAL", "icon", "HEADSET"), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-185", value = "入力項目は、前にある選択の項目で決めた選択肢を選んだときだけ表示し、表示しない項目の答えは依頼に残さない")
    void aFieldIsShownOnlyForAnOptionOfAnEarlierSelectField() {
        String key = createItService();
        Map<String, Object> version = field(null, "macOS のバージョン", "SHORT_TEXT", List.of());
        version.put("shownWhen", Map.of("field", 0, "option", "Mac"));
        MvcTestResult created = post(
                "/api/services/" + key + "/request-types",
                requestType("PC", List.of(field(null, "OS", "SELECT", List.of("Windows", "Mac")), version)),
                admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(read(created, "$.fields[1].shownWhen.option")).isEqualTo("Mac");
        assertThat(created)
                .bodyJson()
                .extractingPath("$.fields[1].shownWhen.field")
                .isEqualTo(0);
        assertThat(created).bodyJson().extractingPath("$.fields[0].shownWhen").isNull();
        String typeId = read(created, "$.id");
        String osId = read(created, "$.fields[0].id");
        String versionId = read(created, "$.fields[1].id");
        RequestPostProcessor customer = signedIn("itservice.customer@example.com", "お客様", "CUSTOMER");

        MvcTestResult windows = post(
                "/api/services/" + key + "/requests",
                Map.of(
                        "requestTypeId",
                        typeId,
                        "summary",
                        "遅い",
                        "details",
                        "",
                        "answers",
                        Map.of(osId, "Windows", versionId, "15")),
                customer);
        assertThat(windows).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(windows, "$.answers[*].label")).containsExactly("OS");
        assertThat(post(
                        "/api/services/" + key + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "遅い", "details", "", "answers", Map.of(osId, "Mac")),
                        customer))
                .hasStatus(HttpStatus.BAD_REQUEST);

        Map<String, Object> reordered = field(versionId, "macOS のバージョン", "SHORT_TEXT", List.of());
        reordered.put("shownWhen", Map.of("field", 1, "option", "Mac"));
        assertThat(put(
                        "/api/services/" + key + "/request-types/" + typeId,
                        requestType("PC", List.of(reordered, field(osId, "OS", "SELECT", List.of("Windows", "Mac")))),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        Map<String, Object> plain = field(versionId, "macOS のバージョン", "SHORT_TEXT", List.of());
        MvcTestResult cleared = put(
                "/api/services/" + key + "/request-types/" + typeId,
                requestType("PC", List.of(field(osId, "OS", "SELECT", List.of("Windows", "Mac")), plain)),
                admin);
        assertThat(cleared).bodyJson().extractingPath("$.fields[1].shownWhen").isNull();
    }

    private String createItService() {
        String key = newKey();
        assertThat(post("/api/services", itService(key, "テスト"), admin)).hasStatus(HttpStatus.CREATED);
        return key;
    }

    private String unusedTwoCharacterKey() {
        for (char first = 'A'; first <= 'Z'; first++) {
            for (char second : "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray()) {
                String candidate = "" + first + second;
                boolean taken = jdbc.sql("SELECT EXISTS (SELECT 1 FROM services WHERE key = :key)")
                        .param("key", candidate)
                        .query(Boolean.class)
                        .single();
                if (!taken) {
                    return candidate;
                }
            }
        }
        throw new IllegalStateException("every two-character key is taken");
    }

    private static String newKey() {
        return "T" + KEYS.incrementAndGet() + "X";
    }

    private static Map<String, Object> itService(String key, String name) {
        return Map.of("key", key, "name", name, "description", "");
    }

    private static Map<String, Object> requestType(String name, List<Map<String, Object>> fields) {
        return Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", fields);
    }

    private static Map<String, Object> grouped(String name, String group) {
        return Map.of(
                "name",
                name,
                "description",
                "",
                "group",
                group,
                "workCategory",
                "SERVICE_REQUEST",
                "fields",
                List.of());
    }

    private static Map<String, Object> field(@Nullable String id, String label, String kind, List<String> options) {
        Map<String, Object> field =
                new HashMap<>(Map.of("label", label, "kind", kind, "required", true, "options", options));
        if (id != null) {
            field.put("id", id);
        }
        return field;
    }
}
