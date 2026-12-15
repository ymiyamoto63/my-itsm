package com.example.backend.configuration.asset;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AssetApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final String MISSING = "00000000-0000-0000-0000-000000000000";

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String aliceEmail = "";
    private String run = "";
    private String laptops = "";

    @BeforeEach
    void setUp() {
        run = String.valueOf(RUNS.incrementAndGet());
        aliceEmail = "asset" + run + ".alice@example.com";
        admin = signedIn("asset.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("asset.agent@example.com", "担当者", "AGENT");
        alice = signedIn(aliceEmail, "アリス", "CUSTOMER");
        laptops = createType("ノート PC " + run, List.of("シリアル番号", "OS"));
        assertThat(post("/api/services", Map.of("key", "AS" + run, "name", "資産 " + run, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-301", value = "資産の種類と属性は管理者だけが決め、スタッフは種類の一覧を見られ、お客様は見られない")
    void adminsDefineAssetTypesThatStaffCanRead() {
        String uri = "/api/asset-types/" + laptops;

        assertThat(readAll(get("/api/asset-types", agent), "$[*].name")).contains("ノート PC " + run);
        assertThat(get("/api/asset-types", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/asset-types", type("サーバー", List.of()), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(uri, type("ノート PC " + run, List.of("シリアル番号", "OS", "購入日")), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.attributes")
                .isEqualTo(List.of("シリアル番号", "OS", "購入日"));
        assertThat(post("/api/asset-types", type("ノート pc " + run, List.of()), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/asset-types", type("サーバー " + run, List.of("OS", "os")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/asset-types/00000000-0000-0000-0000-000000000000", type("無い", List.of()), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-303", value = "スタッフは資産を種類・名前・使う人・属性とともに登録し、変え、消せ、お客様はできない")
    void agentsRecordAssetsWithTheirUserAndAttributes() {
        MvcTestResult created = createAsset(laptops, "PC-001", aliceEmail, Map.of("シリアル番号", "SN-1", "OS", ""));

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.owner.displayName").isEqualTo("アリス");
        assertThat(created).bodyJson().extractingPath("$.type.name").isEqualTo("ノート PC " + run);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.attributes")
                .isEqualTo(List.of(Map.of("name", "シリアル番号", "value", "SN-1")));
        String id = read(created, "$.id");

        MvcTestResult updated =
                put("/api/assets/" + id, asset(laptops, "PC-001", null, Map.of("OS", "Windows 11")), agent);
        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.owner").isNull();
        assertThat(readAll(updated, "$.attributes[*].value")).containsExactly("Windows 11");

        assertThat(createAsset(laptops, "pc-001", null, Map.of())).hasStatus(HttpStatus.CONFLICT);
        assertThat(createAsset(laptops, "PC-002", "nobody@example.com", Map.of()))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(createAsset(laptops, "PC-002", "not an address", Map.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(createAsset(laptops, "PC-002", null, Map.of("色", "黒"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/assets", asset(laptops, "PC-003", null, Map.of()), alice))
                .hasStatus(HttpStatus.FORBIDDEN);

        assertThat(get("/api/assets/" + id, agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("PC-001");
        assertThat(createAsset(MISSING, "PC-004", null, Map.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(delete("/api/assets/" + id, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/assets/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/assets/" + id, asset(laptops, "PC-001", null, Map.of()), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/assets/" + id, agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-304", value = "スタッフは資産を、名前・使う人・属性の値の言葉と種類で探せる")
    void agentsFindAssetsByNameUserOrAttribute() {
        String phones = createType("スマートフォン " + run, List.of("電話番号"));
        String laptop = read(createAsset(laptops, "検索用 PC " + run, aliceEmail, Map.of()), "$.id");
        String phone = read(createAsset(phones, "検索用 電話 " + run, null, Map.of("電話番号", "090-" + run)), "$.id");

        assertThat(search("q=" + "検索用&type=" + phones)).containsExactly(phone);
        assertThat(search("q=" + "asset" + run + ".alice")).containsExactly(laptop);
        assertThat(search("q=090-" + run)).containsExactly(phone);
        assertThat(search("type=" + laptops)).containsExactly(laptop);
        assertThat(get("/api/assets", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-305", value = "資産の名前は、同じ資産の顧客の中 (顧客の無い資産どうしも) で、大文字と小文字を区別せずに重ならない")
    void assetNamesAreUniqueWithinEachCustomer() {
        String first = read(post("/api/organizations", Map.of("name", "資産の組織 1-" + run), admin), "$.id");
        String second = read(post("/api/organizations", Map.of("name", "資産の組織 2-" + run), admin), "$.id");

        assertThat(post("/api/assets", customerAsset("ルーター " + run, first), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/assets", customerAsset("ルーター " + run, second), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(createAsset(laptops, "ルーター " + run, null, Map.of())).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/assets", customerAsset("るーたー " + run, first), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/assets", customerAsset("ルーター " + run, first), agent))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(createAsset(laptops, "ルーター " + run, null, Map.of())).hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/assets", customerAsset("RT-" + run, first), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/assets", customerAsset("rt-" + run, first), agent))
                .hasStatus(HttpStatus.CONFLICT);
    }

    private Map<String, @Nullable Object> customerAsset(String name, String organization) {
        Map<String, @Nullable Object> body = asset(laptops, name, null, Map.of());
        body.put("customer", Map.of("kind", "ORGANIZATION", "id", organization));
        return body;
    }

    @Test
    @Requirement(id = "R69-0-306")
    void anOrganizationWithAssetsIsKeptUntilTheAssetsAreGone() {
        String organization = read(post("/api/organizations", Map.of("name", "資産の持ち主 " + run), admin), "$.id");
        String router = read(post("/api/assets", customerAsset("ルーター " + run, organization), agent), "$.id");

        assertThat(delete("/api/organizations/" + organization, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(get("/api/assets/" + router, agent)).hasStatusOk();

        assertThat(delete("/api/assets/" + router, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/organizations/" + organization, admin)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R69-0-306", value = "資産のある種類と組織は、その資産が無くなるまで消せない")
    void aTypeWithAssetsCannotBeDeleted() {
        String id = read(createAsset(laptops, "PC-100", null, Map.of()), "$.id");

        assertThat(delete("/api/asset-types/" + laptops, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete("/api/assets/" + id, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/asset-types/" + laptops, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/asset-types/" + laptops, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-379", value = "スタッフは依頼に資産を 20 件まで結び付け、資産からそれを使う依頼を見られる")
    void agentsTieAssetsToRequestsAndSeeTheRequestsOfAnAsset() {
        String first = read(createAsset(laptops, "PC-200", aliceEmail, Map.of()), "$.id");
        String second = read(createAsset(laptops, "PC-201", null, Map.of()), "$.id");
        String request = submitRequest();

        assertThat(readAll(link(request, List.of(first, second), agent), "$[*].name"))
                .containsExactlyInAnyOrder("PC-200", "PC-201");
        assertThat(readAll(get("/api/requests/" + request + "/assets", agent), "$[*].name"))
                .containsExactly("PC-200", "PC-201");
        assertThat(readAll(get("/api/assets/" + first + "/requests", agent), "$[*].key"))
                .containsExactly(request);
        handOnlyTo(request.substring(0, request.indexOf('-')), List.of("asset.agent@example.com"), admin);
        RequestPostProcessor outsider = signedIn("asset.outsider@example.com", "別の担当者", "AGENT");
        assertThat(readAll(get("/api/assets/" + first + "/requests", outsider), "$[*].key"))
                .isEmpty();
        assertThat(readAll(get("/api/assets/" + first + "/requests", agent), "$[*].key"))
                .containsExactly(request);

        assertThat(readAll(link(request, List.of(second), agent), "$[*].name")).containsExactly("PC-201");
        assertThat(readAll(get("/api/assets/" + first + "/requests", agent), "$[*].key"))
                .isEmpty();
        assertThat(link(request, List.of("00000000-0000-0000-0000-000000000000"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get("/api/requests/" + request + "/assets", agent), "$[*].name"))
                .containsExactly("PC-201");

        assertThat(delete("/api/assets/" + second, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/requests/" + request + "/assets", agent), "$[*].name"))
                .isEmpty();
        assertThat(get("/api/assets/" + second + "/requests", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-379")
    void aRequestUsesAtMostTwentyAssets() {
        List<String> twenty = IntStream.range(0, 20)
                .mapToObj(index -> read(createAsset(laptops, "台数 " + index, null, Map.of()), "$.id"))
                .toList();
        String request = submitRequest();

        assertThat(readAll(link(request, twenty, agent), "$[*].id")).hasSize(20);
        List<String> twentyOne = new ArrayList<>(twenty);
        twentyOne.add(read(createAsset(laptops, "台数 20", null, Map.of()), "$.id"));
        assertThat(link(request, twentyOne, agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-391", value = "依頼を出すときに付けられる資産は 20 件まで")
    void aCustomerRaisesARequestWithAtMostTwentyOfTheirAssets() {
        List<String> twenty = IntStream.range(0, 20)
                .mapToObj(index -> read(createAsset(laptops, "持ち物 " + index, aliceEmail, Map.of()), "$.id"))
                .toList();
        String typeId = createRequestType();

        MvcTestResult created = raise(typeId, twenty);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get("/api/requests/" + read(created, "$.key") + "/assets", agent), "$[*].id"))
                .containsExactlyInAnyOrderElementsOf(twenty);
        List<String> twentyOne = new ArrayList<>(twenty);
        twentyOne.add(read(createAsset(laptops, "持ち物 20", aliceEmail, Map.of()), "$.id"));
        assertThat(raise(typeId, twentyOne)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-380", value = "お客様は依頼の資産を変えられず、資産を使う依頼も見られない")
    void customersCannotChangeTheAssetsOfARequestNorSeeTheRequestsOfAnAsset() {
        String asset = read(createAsset(laptops, "PC-300", aliceEmail, Map.of()), "$.id");
        String request = submitRequest();

        assertThat(readAll(get("/api/requests/" + request + "/assets", alice), "$[*].name"))
                .isEmpty();
        assertThat(link(request, List.of(asset), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/assets/" + asset + "/requests", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(link("IT-999999", List.of(asset), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private String createType(String name, List<String> attributes) {
        MvcTestResult created = post("/api/asset-types", type(name, attributes), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private static Map<String, Object> type(String name, List<String> attributes) {
        return Map.of("name", name, "attributes", attributes);
    }

    private MvcTestResult createAsset(String type, String name, @Nullable String owner, Map<String, String> values) {
        return post("/api/assets", asset(type, name, owner, values), agent);
    }

    private static Map<String, @Nullable Object> asset(
            String type, String name, @Nullable String owner, Map<String, String> values) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("typeId", type);
        body.put("name", name);
        body.put("owner", owner);
        body.put("attributes", values);
        return body;
    }

    private List<String> search(String query) {
        MvcTestResult result = get("/api/assets?" + query, agent);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].id");
    }

    private MvcTestResult link(String request, List<String> assets, RequestPostProcessor as) {
        return put("/api/requests/" + request + "/assets", Map.of("assetIds", assets), as);
    }

    private String submitRequest() {
        MvcTestResult created = raise(createRequestType(), List.of());
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String createRequestType() {
        return read(
                post(
                        "/api/services/AS" + run + "/request-types",
                        Map.of("name", "故障", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    private MvcTestResult raise(String typeId, List<String> assets) {
        return post(
                "/api/services/AS" + run + "/requests",
                Map.of(
                        "requestTypeId",
                        typeId,
                        "summary",
                        "PC が起動しない",
                        "details",
                        "",
                        "answers",
                        Map.of(),
                        "assetIds",
                        assets),
                alice);
    }
}
