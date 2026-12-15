package com.example.backend.integration.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.integration.assistant.application.ScreenReader;
import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.Proposal;
import com.example.backend.integration.assistant.domain.ScreenContext;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.FieldKind;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Answer;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AssistantApiTest extends ApiTest {

    private static final String REPLIES = "/api/assistant/replies";
    private static final Duration STREAM_WAIT = Duration.ofSeconds(10);
    private static final String INTERNAL = "社内メモ: 回線業者に連絡済み";
    private static final String PUBLIC = "お客様への返信: 確認しています";

    @Autowired
    private ScriptedAssistantAgent agentScript;

    @Autowired
    private ScreenReader screens;

    @Autowired
    private UserDetailsService accountDetails;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor bob;
    private String stamp = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        stamp = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("assistant.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("assistant.agent." + stamp + "@example.com", "担当者", "AGENT");
        alice = signedIn("assistant.alice." + stamp + "@example.com", "アリス", "CUSTOMER");
        bob = signedIn("assistant.bob." + stamp + "@example.com", "ボブ", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "相談", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        assertThat(put("/api/settings/assistant", Map.of("enabled", true), admin))
                .hasStatusOk();
    }

    @AfterEach
    void disconnect() {
        agentScript.disconnect();
        assertThat(put("/api/settings/assistant", Map.of("enabled", true), admin))
                .hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-226", value = "AI に接続されていないときは「AI に接続されていません」と答え、答えの途中で失敗したときは失敗を知らせる")
    void answersThatNoAiIsConnectedWithoutAnApiKey() {
        assertThat(get("/api/assistant", alice))
                .bodyJson()
                .isLenientlyEqualTo("{\"enabled\": true, \"connected\": false}");

        MvcTestResult replied = ask("VPN につながらない", null, alice);

        assertThat(replied).hasStatusOk();
        assertThat(events(replied)).containsExactly("not-connected", "done");
    }

    @Test
    void answersToTheEndWhenAskedWithAnApiToken() {
        String secret = read(post("/api/account/tokens", Map.of("name", "アシスタント"), alice), "$.secret");

        MvcTestResult replied = mvc.post()
                .uri(REPLIES)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + secret)
                .contentType("application/json")
                .content("{\"history\": [], \"text\": \"VPN\", \"context\": null}")
                .exchange(STREAM_WAIT);

        assertThat(replied).hasStatusOk();
        assertThat(events(replied)).containsExactly("not-connected", "done");
    }

    @Test
    @Requirement(id = "R69-0-222", value = "AI アシスタントの答えは少しずつ届き、出典には検索で見つかったもののうち答えが引いたアプリの中の画面だけを示す")
    void streamsTheAnswerAndCitesOnlyTheArticlesTheSearchReturned() {
        agentScript.answerWith(new ScriptedAssistantAgent.Script(
                List.of("証明書を", "入れ直してください [1][5]"),
                List.of(
                        new SearchResult(1, "ARTICLE:1", "社外から VPN", "/portal/NET/articles/1"),
                        new SearchResult(2, "ARTICLE:2", "使わない記事", "/portal/NET/articles/2")),
                false));

        MvcTestResult replied = stream(
                Map.of(
                        "history",
                        List.of(Map.of("from", "USER", "text", "VPN"), Map.of("from", "ASSISTANT", "text", "どこからですか")),
                        "text",
                        "社外から"),
                alice);

        assertThat(replied).hasStatusOk();
        assertThat(events(replied)).containsExactly("text", "text", "proposals", "citations", "done");
        assertThat(body(replied))
                .contains("{\"text\":\"証明書を\"}")
                .contains("[{\"n\":1,\"title\":\"社外から VPN\",\"path\":\"/portal/NET/articles/1\"}]");
        ScriptedAssistantAgent.Run run = agentScript.runs().getFirst();
        assertThat(run.asker().value().toString()).isEqualTo(idOf("assistant.alice." + stamp + "@example.com"));
        assertThat(run.conversation())
                .extracting(ConversationTurn::speaker, ConversationTurn::text)
                .containsExactly(
                        tuple(ConversationTurn.Speaker.USER, "VPN"),
                        tuple(ConversationTurn.Speaker.ASSISTANT, "どこからですか"),
                        tuple(ConversationTurn.Speaker.USER, "社外から"));
    }

    @Test
    @Requirement(id = "R69-0-219", value = "AI アシスタントには見ている依頼や記事を添えて質問でき、スタッフには社内メモと読める添付も渡し、お客様には自分に見える返信だけを渡す")
    void staffSendInternalNotesAndAttachmentsWhileCustomersSendOnlyWhatTheySee() {
        agentScript.answerWith(new ScriptedAssistantAgent.Script(List.of("まとめです"), List.of(), false));
        String form = upload("form.txt", "text/plain", "申請の控え", alice);
        String key = submit(List.of(form));
        String log = upload("log.txt", "text/plain", "ERROR: tunnel down", agent);
        String image = upload("screen.png", "image/png", "not really a picture", agent);
        assertThat(comment(key, INTERNAL, true, List.of(log, image))).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, PUBLIC, false, List.of())).hasStatus(HttpStatus.CREATED);
        Map<String, Object> request = Map.of("kind", "REQUEST", "key", key);

        assertThat(ask("要約して", request, agent)).hasStatusOk();
        assertThat(ask("状況は?", request, alice)).hasStatusOk();

        String staffScreen = agentScript.runs().get(0).conversation().getLast().text();
        assertThat(staffScreen)
                .contains("依頼 " + key + ": VPN が切れる " + stamp)
                .contains("本文:\n社外から使えない")
                .contains("(社内メモ): " + INTERNAL)
                .contains("担当者: " + PUBLIC)
                .contains("添付 form.txt:\n申請の控え")
                .contains("添付 log.txt:\nERROR: tunnel down")
                .contains("添付 screen.png")
                .doesNotContain("not really a picture")
                .endsWith("質問: 要約して");
        String customerScreen =
                agentScript.runs().get(1).conversation().getLast().text();
        assertThat(customerScreen)
                .contains("依頼 " + key)
                .contains(PUBLIC)
                .doesNotContain(INTERNAL)
                .doesNotContain("form.txt")
                .doesNotContain("log.txt")
                .doesNotContain("tunnel down");
    }

    @Test
    @Requirement(id = "R69-0-220")
    void anAgentCannotReadTheScreenOfAServiceTheyDoNotHandle() {
        agentScript.answerWith(new ScriptedAssistantAgent.Script(List.of("…"), List.of(), false));
        String key = submit();
        String department = jdbc.sql("INSERT INTO departments (name) VALUES (:name) RETURNING id")
                .param("name", "担当外の主管部 " + stamp)
                .query(UUID.class)
                .single()
                .toString();
        jdbc.sql("UPDATE services SET department_id = CAST(:department AS uuid) WHERE key = :key")
                .param("department", department)
                .param("key", itServiceKey)
                .update();
        assertThat(get("/api/requests/" + key, agent)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(ask("要約して", Map.of("kind", "REQUEST", "key", key), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(agentScript.runs()).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-220", value = "質問した人が見られない依頼や記事を添えた質問は、見つからないとして断る")
    void aScreenTheAskerCannotSeeIsNotFound() {
        agentScript.answerWith(new ScriptedAssistantAgent.Script(List.of("…"), List.of(), false));
        String key = submit();

        assertThat(ask("要約して", Map.of("kind", "REQUEST", "key", key), bob)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(ask(
                        "要約して",
                        Map.of("kind", "ARTICLE", "key", UUID.randomUUID().toString(), "itService", itServiceKey),
                        bob))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(ask("要約して", Map.of("kind", "ARTICLE", "key", "not-an-id", "itService", itServiceKey), bob))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(agentScript.runs()).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-219")
    void anArticleOnTheScreenIsSentWithItsBody() {
        agentScript.answerWith(new ScriptedAssistantAgent.Script(List.of("…"), List.of(), false));
        String article = read(
                post(
                        "/api/services/" + itServiceKey + "/articles",
                        Map.of(
                                "title",
                                "プリンターの設定 " + stamp,
                                "body",
                                "ドライバーを入れます",
                                "published",
                                true,
                                "audience",
                                "PUBLIC",
                                "customers",
                                List.of()),
                        agent),
                "$.id");

        assertThat(ask("手順は?", Map.of("kind", "ARTICLE", "key", article, "itService", itServiceKey), bob))
                .hasStatusOk();

        assertThat(agentScript.runs().getFirst().conversation().getLast().text())
                .contains("ナレッジの記事: プリンターの設定 " + stamp + "\nドライバーを入れます");
    }

    @Test
    @Requirement(id = "R69-0-223")
    void sendsTheProposalsForTheAskerToConfirm() {
        String key = submit();
        agentScript.answerWith(new ScriptedAssistantAgent.Script(
                List.of("案を作りました"),
                List.of(),
                List.of(
                        new Proposal.NewRequest(
                                new ItServiceKey(itServiceKey),
                                "相談",
                                new RequestTypeId(UUID.fromString(typeId)),
                                "相談",
                                new RequestContent(
                                        "プリンターが動かない",
                                        "3 階",
                                        List.of(new Answer(
                                                new FieldId(UUID.fromString(typeId)),
                                                "場所",
                                                FieldKind.SHORT_TEXT,
                                                "本社")))),
                        new Proposal.Reply(RequestKey.parse(key), "VPN が切れる " + stamp, "再起動しました", false, false)),
                false));

        MvcTestResult replied = ask("依頼を出して", null, alice);

        assertThat(events(replied)).containsExactly("text", "proposals", "citations", "done");
        String proposals = body(replied)
                .lines()
                .filter(line -> line.contains("\"kind\":\"REQUEST\""))
                .findFirst()
                .orElseThrow()
                .substring("data:".length());
        assertThat(JsonPath.<List<Map<String, Object>>>read(proposals, "$"))
                .containsExactly(
                        Map.of(
                                "kind", "REQUEST",
                                "itService", itServiceKey,
                                "itServiceName", "相談",
                                "requestTypeId", typeId,
                                "requestTypeName", "相談",
                                "summary", "プリンターが動かない",
                                "details", "3 階",
                                "answers", List.of(Map.of("fieldId", typeId, "label", "場所", "value", "本社"))),
                        Map.of(
                                "kind",
                                "REPLY",
                                "key",
                                key,
                                "summary",
                                "VPN が切れる " + stamp,
                                "body",
                                "再起動しました",
                                "internal",
                                false,
                                "asStaff",
                                false));
    }

    @Test
    @Requirement(id = "R69-0-226")
    void aFailedAnswerEndsTheStreamWithFailed() {
        agentScript.answerWith(new ScriptedAssistantAgent.Script(List.of("途中まで"), List.of(), true));

        MvcTestResult replied = ask("VPN", null, alice);

        assertThat(events(replied)).containsExactly("text", "failed");
    }

    @Test
    @Requirement(id = "R69-0-218", value = "AI アシスタントを全体で有効・無効にできるのは管理者だけで、無効にすると誰も質問できず、切り替えは監査ログに残る")
    void onlyAdminsTurnTheAssistantOffAndThenNobodyCanAsk() {
        assertThat(put("/api/settings/assistant", Map.of("enabled", false), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/settings/assistant", Map.of("enabled", false), alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/assistant", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);

        assertThat(put("/api/settings/assistant", Map.of("enabled", false), admin))
                .bodyJson()
                .isLenientlyEqualTo("{\"enabled\": false, \"connected\": false}");

        assertThat(get("/api/assistant", alice)).bodyJson().isLenientlyEqualTo("{\"enabled\": false}");
        assertThat(ask("VPN", null, alice)).hasStatus(HttpStatus.NOT_FOUND);
        String log = body(get("/api/audit-log?area=USERS", admin));
        assertThat(JsonPath.<String>read(log, "$.entries[0].action")).isEqualTo("ASSISTANT_CHANGED");
        assertThat(JsonPath.<List<Map<String, String>>>read(log, "$.entries[0].changes[*]"))
                .containsExactly(Map.of("field", "assistantEnabled", "before", "true", "after", "false"));
    }

    @Test
    @Requirement(id = "R69-0-227")
    void refusesAnEmptyQuestion() {
        assertThat(ask(" ", null, alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R67-1-1", value = "1 人が AI アシスタントに送れる質問は 1 時間に 60 件までで、超えると 429 と再試行までの秒数を返す")
    void oneAccountCanAskSixtyQuestionsAnHour() {
        for (int i = 0; i < 60; i++) {
            assertThat(ask("VPN " + i, null, alice)).hasStatusOk();
        }

        MvcTestResult limited = ask("VPN", null, alice);
        assertThat(limited).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(limited).headers().hasValue("Retry-After", "3600");
        assertThat(ask("VPN", null, bob)).hasStatusOk();

        time.advance(Duration.ofHours(1));

        assertThat(ask("VPN", null, alice)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R67-1-2", value = "1 つの IP アドレスから AI アシスタントに送れる質問は 1 時間に 600 件まで")
    void oneAddressCanAskSixHundredQuestionsAnHour() {
        jdbc.sql("""
                        INSERT INTO limited_attempts (kind, account, client_address, attempted_at)
                        SELECT 'ASSISTANT_QUESTION', 'someone-' || n, '127.0.0.1', :now
                        FROM generate_series(1, 600) AS n
                        """).param("now", OffsetDateTime.now(time)).update();

        assertThat(ask("VPN", null, alice)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(mvc.post()
                        .uri(REPLIES)
                        .with(bob)
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.20");
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"history\": [], \"text\": \"VPN\", \"context\": null}")
                        .exchange(STREAM_WAIT))
                .hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-405", value = "アシスタントへの質問に添えられる会話の履歴は 100 発言までで、超えると受け付けない")
    void aQuestionCarriesAtMostOneHundredTurnsOfTheConversation() {
        List<Map<String, String>> hundred = IntStream.range(0, 100)
                .mapToObj(index -> Map.of("from", index % 2 == 0 ? "USER" : "ASSISTANT", "text", "発言 " + index))
                .toList();
        List<Map<String, String>> tooMany = Stream.concat(
                        hundred.stream(), Stream.of(Map.of("from", "USER", "text", "発言 100")))
                .toList();

        assertThat(stream(Map.of("history", hundred, "text", "続き"), alice)).hasStatusOk();
        assertThat(stream(Map.of("history", tooMany, "text", "続き"), alice)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-406", value = "アシスタントに見せる画面の内容は 20,000 文字まで、そのうち添付の中身は 1 つにつき 4,000 文字までで、超えた分は切り捨てる")
    void theScreenIsCutAtTwentyThousandCharactersAndEachAttachmentAtFourThousand() {
        List<String> files = new ArrayList<>();
        files.add(upload("whole.txt", "text/plain", "a".repeat(ScreenReader.ATTACHMENT_LIMIT), agent));
        for (int n = 0; n < 5; n++) {
            time.advance(Duration.ofSeconds(1));
            String letter = String.valueOf((char) ('b' + n));
            files.add(
                    upload("long" + n + ".txt", "text/plain", letter.repeat(ScreenReader.ATTACHMENT_LIMIT + 1), agent));
        }
        String key = submit();
        assertThat(comment(key, INTERNAL, true, files)).hasStatus(HttpStatus.CREATED);

        SignedInUser viewer =
                (SignedInUser) accountDetails.loadUserByUsername("assistant.agent." + stamp + "@example.com");
        String screen;
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(viewer, null, viewer.getAuthorities()));
        try {
            screen = screens.describe(viewer.user(), new ScreenContext(ScreenContext.Kind.REQUEST, key, null));
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertThat(screen)
                .hasSize(ScreenReader.SCREEN_LIMIT)
                .contains("添付 whole.txt:\n" + "a".repeat(ScreenReader.ATTACHMENT_LIMIT) + "\n\n添付 long0.txt:\n"
                        + "b".repeat(ScreenReader.ATTACHMENT_LIMIT) + "\n\n添付 long1.txt:\n")
                .doesNotContain("b".repeat(ScreenReader.ATTACHMENT_LIMIT + 1));
    }

    private MvcTestResult ask(String text, @Nullable Map<String, Object> context, RequestPostProcessor as) {
        Map<String, Object> question = new HashMap<>();
        question.put("history", List.of());
        question.put("text", text);
        question.put("context", context);
        return stream(question, as);
    }

    private MvcTestResult stream(Map<String, Object> question, RequestPostProcessor as) {
        return mvc.post()
                .uri(REPLIES)
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(question))
                .exchange(STREAM_WAIT);
    }

    private static List<String> events(MvcTestResult result) {
        return body(result)
                .lines()
                .filter(line -> line.startsWith("event:"))
                .map(line -> line.substring("event:".length()).strip())
                .toList();
    }

    private String submit() {
        return submit(List.of());
    }

    private String submit(List<String> attachmentIds) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of(
                        "requestTypeId",
                        typeId,
                        "summary",
                        "VPN が切れる " + stamp,
                        "details",
                        "社外から使えない",
                        "answers",
                        Map.of(),
                        "attachmentIds",
                        attachmentIds),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String upload(String name, String type, String content, RequestPostProcessor as) {
        return read(
                mvc.post()
                        .uri("/api/attachments")
                        .multipart()
                        .file(new MockMultipartFile("file", name, type, content.getBytes(StandardCharsets.UTF_8)))
                        .with(as)
                        .with(csrf())
                        .exchange(),
                "$.id");
    }

    private MvcTestResult comment(String key, String body, boolean internal, List<String> attachmentIds) {
        return post(
                "/api/requests/" + key + "/comments",
                Map.of("body", body, "internal", internal, "attachmentIds", attachmentIds),
                agent);
    }
}
