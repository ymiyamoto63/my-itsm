package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RequestApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;

    private String itServiceKey = "";
    private String typeId = "";
    private String appFieldId = "";
    private String impactFieldId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("request.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("request.agent@example.com", "担当者", "AGENT");
        alice = signedIn("request.alice@example.com", "アリス", "CUSTOMER");
        bob = signedIn("request.bob@example.com", "ボブ", "CUSTOMER");

        itServiceKey = "R" + KEYS.incrementAndGet() + "Q";
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "依頼テスト", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/services/" + itServiceKey + "/request-types",
                Map.of(
                        "name",
                        "PC のトラブル",
                        "description",
                        "",
                        "workCategory",
                        "SERVICE_REQUEST",
                        "fields",
                        List.of(
                                Map.of("label", "アプリ", "kind", "SHORT_TEXT", "required", false, "options", List.of()),
                                Map.of(
                                        "label",
                                        "影響",
                                        "kind",
                                        "SELECT",
                                        "required",
                                        true,
                                        "options",
                                        List.of("自分だけ", "全社")))),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        typeId = read(type, "$.id");
        appFieldId = read(type, "$.fields[0].id");
        impactFieldId = read(type, "$.fields[1].id");
    }

    @Test
    @Requirement(id = "R69-0-1", value = "お客様が出した依頼には、サービスのキーと通し番号を合わせた番号が付き、依頼はサポート待ち・未割り当て・優先度「中」で届く")
    void customerSubmitsRequestsNumberedPerItService() {
        MvcTestResult first = submit(alice, Map.of(appFieldId, " Outlook ", impactFieldId, "全社"));

        assertThat(first).hasStatus(HttpStatus.CREATED).hasHeader("Location", "/api/requests/" + itServiceKey + "-1");
        assertThat(first).bodyJson().extractingPath("$.status.category").isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(first).bodyJson().extractingPath("$.requestTypeName").isEqualTo("PC のトラブル");
        assertThat(first)
                .bodyJson()
                .extractingPath("$.answers[*].label")
                .asArray()
                .containsExactly("アプリ", "影響");
        assertThat(first)
                .bodyJson()
                .extractingPath("$.answers[*].value")
                .asArray()
                .containsExactly("Outlook", "全社");

        assertThat(submit(bob, Map.of(impactFieldId, "自分だけ")))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.key")
                .isEqualTo(itServiceKey + "-2");
    }

    @Test
    @Requirement(id = "R69-0-2")
    void blankOptionalAnswersAreLeftOut() {
        assertThat(submit(alice, Map.of(appFieldId, "  ", impactFieldId, "全社")))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.answers[*].label")
                .asArray()
                .containsExactly("影響");
    }

    @Test
    @Requirement(id = "R69-0-2", value = "依頼の件名と必須の項目は欠かせず、選択の項目は選択肢から選び、フォームに無い項目の答えは受け付けず、空の任意の項目と条件で隠れた項目は残さない")
    void answersMustFitTheForm() {
        assertThat(submit(alice, Map.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(alice, Map.of(impactFieldId, "部署"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(alice, Map.of(impactFieldId, "全社", typeId, "x"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of(
                                "requestTypeId",
                                typeId,
                                "summary",
                                " ",
                                "details",
                                "",
                                "answers",
                                Map.of(impactFieldId, "全社")),
                        alice))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-4")
    void unknownRequestTypeIsNotFound() {
        assertThat(post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of(
                                "requestTypeId",
                                "00000000-0000-7000-8000-000000000000",
                                "summary",
                                "x",
                                "details",
                                "",
                                "answers",
                                Map.of()),
                        alice))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-4")
    void requestTypeOfAnotherItServiceIsNotFound() {
        String otherItService = "R" + KEYS.incrementAndGet() + "Q";
        assertThat(post("/api/services", Map.of("key", otherItService, "name", "別のサービス", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(post(
                        "/api/services/" + otherItService + "/requests",
                        Map.of("requestTypeId", typeId, "summary", "x", "details", "", "answers", Map.of()),
                        alice))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void customersSeeOnlyTheirOwnRequestsAndAgentsSeeAll() {
        String key = read(submit(alice, Map.of(impactFieldId, "全社")), "$.key");

        assertThat(mvc.get().uri("/api/requests/" + key).with(alice)).hasStatusOk();
        assertThat(mvc.get().uri("/api/requests/" + key).with(bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/requests/" + key).with(agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-5")
    void myRequestsAreNewestFirst() {
        String older = read(submit(alice, Map.of(impactFieldId, "全社")), "$.key");
        String newer = read(submit(alice, Map.of(impactFieldId, "自分だけ")), "$.key");
        String bobs = read(submit(bob, Map.of(impactFieldId, "全社")), "$.key");

        MvcTestResult mine = mvc.get().uri("/api/requests/mine").with(alice).exchange();
        List<String> keys = readAll(mine, "$[*].key");

        assertThat(keys).containsSubsequence(newer, older).doesNotContain(bobs);
    }

    @Test
    @Requirement(id = "R69-0-3", value = "依頼は、リクエストタイプが消されたり作業の分類が変わったりしても、出したときのリクエストタイプの名前・答え・作業の分類のまま残る")
    void requestKeepsItsContentWhenTheRequestTypeIsDeleted() {
        String key = read(submit(alice, Map.of(impactFieldId, "全社")), "$.key");

        assertThat(mvc.delete()
                        .uri("/api/services/" + itServiceKey + "/request-types/" + typeId)
                        .with(admin)
                        .with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult request =
                mvc.get().uri("/api/requests/" + key).with(alice).exchange();
        assertThat(request)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.requestTypeName")
                .isEqualTo("PC のトラブル");
        assertThat(request).bodyJson().extractingPath("$.answers[0].value").isEqualTo("全社");
    }

    @Test
    void malformedRequestKeyIsRejected() {
        assertThat(mvc.get().uri("/api/requests/it-1").with(alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult submit(RequestPostProcessor as, Map<String, String> answers) {
        return post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "PC が動かない", "details", "朝から起動しません", "answers", answers),
                as);
    }
}
