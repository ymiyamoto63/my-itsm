package com.example.backend.integration.assistant.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.integration.assistant.application.AssistantAgent;
import com.example.backend.integration.assistant.application.AssistantTools;
import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.Proposal;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

class ClaudeAgentTest extends ApiTest {

    private static final String INTERNAL = "社内メモ: 回線業者に連絡済み";
    private static final String PUBLIC = "お客様への返信: 確認しています";

    @Autowired
    private AssistantTools tools;

    @Autowired
    private UserDetailsService accounts;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String stamp = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        stamp = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("claude.admin@example.com", "管理者", "ADMIN");
        agent = signedIn(email("agent"), "担当者", "AGENT");
        alice = signedIn(email("alice"), "アリス", "CUSTOMER");
        signedIn(email("bob"), "ボブ", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "回線", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Requirement(id = "R69-0-221", value = "AI アシスタントは質問した人の権限で、その人に見える記事・依頼・コメントだけを使って答え、解決済みの依頼を探すのはスタッフだけ")
    void searchesOnlyTheArticlesTheAskerMayReadAndNumbersThemForCitations() {
        String open = article("VPN の設定 " + stamp, "PUBLIC");
        article("VPN の障害の手順 " + stamp, "STAFF");

        Answer customer = ask(email("alice"), ClaudeAgent.SEARCH_ARTICLES, "{\"query\": \"VPN " + stamp + "\"}");
        Answer staff = ask(email("agent"), ClaudeAgent.SEARCH_ARTICLES, "{\"query\": \"VPN " + stamp + "\"}");

        assertThat(customer.text()).contains("[1] VPN の設定 " + stamp).doesNotContain("障害の手順");
        assertThat(customer.found())
                .containsExactly(new SearchResult(
                        1, "ARTICLE:" + open, "VPN の設定 " + stamp, "/portal/" + itServiceKey + "/articles/" + open));
        assertThat(staff.text()).contains("VPN の設定 " + stamp).contains("VPN の障害の手順 " + stamp);
        assertThat(staff.found()).hasSize(2);
    }

    @Test
    @Requirement(id = "R69-0-221")
    void readsARequestWithOnlyTheCommentsTheAskerSees() {
        String key = submit();
        assertThat(comment(key, INTERNAL, true)).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, PUBLIC, false)).hasStatus(HttpStatus.CREATED);
        String arguments = "{\"key\": \"" + key + "\"}";

        Answer reporter = ask(email("alice"), ClaudeAgent.GET_REQUEST, arguments);
        Answer stranger = ask(email("bob"), ClaudeAgent.GET_REQUEST, arguments);
        Answer staff = ask(email("agent"), ClaudeAgent.GET_REQUEST, arguments);

        assertThat(reporter.text())
                .contains("[1] 依頼 " + key + ": VPN が切れる " + stamp)
                .contains(PUBLIC)
                .doesNotContain(INTERNAL);
        assertThat(reporter.found()).extracting(SearchResult::path).containsExactly("/requests/" + key);
        assertThat(stranger.text()).contains("見つかりません").doesNotContain(stamp);
        assertThat(stranger.found()).isEmpty();
        assertThat(staff.text()).contains("担当者 (社内メモ): " + INTERNAL).contains(PUBLIC);
    }

    @Test
    @Requirement(id = "R69-0-221")
    void staffFindResolvedRequestsTheirQueueShowsAndCustomersCannotSearchThem() {
        String resolved = submit();
        assertThat(transition(resolved, "RESOLVED", agent)).hasStatusOk();
        String open = submit();
        String arguments = "{\"query\": \"" + stamp + "\"}";

        Answer staff = ask(email("agent"), ClaudeAgent.SEARCH_RESOLVED_REQUESTS, arguments);

        assertThat(staff.text())
                .contains("[1] " + resolved + " VPN が切れる " + stamp)
                .doesNotContain(open + " ");
        assertThat(staff.found()).extracting(SearchResult::path).containsExactly("/requests/" + resolved);
        assertThat(tools.forAsker(signIn(email("alice")).user()).searchResolvedRequests(stamp))
                .isEqualTo("担当者だけが使えます。");
    }

    @Test
    @Requirement(id = "R69-0-221")
    void listsOnlyTheAskersOwnRequests() {
        String key = submit();

        assertThat(ask(email("alice"), ClaudeAgent.LIST_MY_REQUESTS, "{}").text())
                .contains(key + " VPN が切れる " + stamp);
        assertThat(ask(email("bob"), ClaudeAgent.LIST_MY_REQUESTS, "{}").text()).isEqualTo("答え: あなたの依頼はありません。");
    }

    @Test
    @Requirement(id = "R69-0-221")
    void listsTheFormsTheAskerMayUseWithTheirFields() {
        String fieldsType = typeWithRequiredField();

        String forms = ask(email("alice"), ClaudeAgent.LIST_REQUEST_FORMS, "{\"service\": \" " + itServiceKey + " \"}")
                .text();

        assertThat(forms)
                .startsWith("答え: サービス " + itServiceKey + " 回線\n")
                .contains("- フォーム " + typeId + " 相談: \n")
                .contains("- フォーム " + fieldsType + " 機器の故障: 壊れた機器\n")
                .contains(" 機器 (SELECT、必須、選択肢 PC / プリンター)");
        assertThat(tools.forAsker(signIn(email("alice")).user()).listRequestForms(null))
                .contains("サービス " + itServiceKey + " 回線");
        assertThat(tools.forAsker(signIn(email("alice")).user()).listRequestForms("NOPE"))
                .contains("見つかりません");
    }

    @Test
    @Requirement(id = "R72-1-4", value = "AI アシスタントは、管理者とエージェントには問題と変更のフォームだけを見せ、インシデントとサービス要求の依頼の案を作らない")
    void showsStaffOnlyTheFormsTheyRaise() {
        String changeType = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "設定の変更", "description", "", "workCategory", "CHANGE", "fields", List.of()),
                        admin),
                "$.id");
        AssistantTools.Toolbox staff = tools.forAsker(signIn(email("agent")).user());

        assertThat(staff.listRequestForms(itServiceKey))
                .contains("- フォーム " + changeType + " 設定の変更")
                .doesNotContain(typeId);
        assertThat(staff.proposeRequest(itServiceKey, typeId, "自分の相談", null, null))
                .contains("問題と変更の依頼だけ");
        assertThat(staff.proposals()).isEmpty();
        assertThat(staff.proposeRequest(itServiceKey, changeType, "設定を変える", null, null))
                .contains("利用者が確かめて送るまで");
        assertThat(staff.proposals()).hasSize(1);
    }

    @Test
    @Requirement(id = "R69-0-223", value = "AI アシスタントは依頼や返信の案を見せるだけで、利用者が確かめて送るまで依頼も返信も作らない")
    void proposesARequestWithoutCreatingIt() {
        String fieldsType = typeWithRequiredField();
        String field =
                read(get("/api/services/" + itServiceKey + "/request-types/" + fieldsType, admin), "$.fields[0].id");

        Answer proposed = ask(
                email("alice"),
                ClaudeAgent.PROPOSE_REQUEST,
                "{\"service\": \"" + itServiceKey + "\", \"form\": \"" + fieldsType
                        + "\", \"summary\": \" プリンターが動かない \", \"fields\": {\"" + field + "\": \"プリンター\"}}");

        assertThat(proposed.text()).contains("利用者が確かめて送るまで、依頼は作られません");
        assertThat(proposed.proposals()).singleElement().isInstanceOfSatisfying(Proposal.NewRequest.class, request -> {
            assertThat(request.itService().value()).isEqualTo(itServiceKey);
            assertThat(request.itServiceName()).isEqualTo("回線");
            assertThat(request.requestType().value().toString()).isEqualTo(fieldsType);
            assertThat(request.requestTypeName()).isEqualTo("機器の故障");
            assertThat(request.content().summary()).isEqualTo("プリンターが動かない");
            assertThat(request.content().details()).isEmpty();
            assertThat(request.content().answers())
                    .extracting(answer -> answer.fieldId().value().toString(), answer -> answer.value())
                    .containsExactly(tuple(field, "プリンター"));
        });
        assertThat(body(get("/api/requests/mine", alice))).isEqualTo("[]");
    }

    @Test
    @Requirement(id = "R69-0-223")
    void tellsTheModelWhatIsWrongWithAProposedRequest() {
        String fieldsType = typeWithRequiredField();
        AssistantTools.Toolbox toolbox = tools.forAsker(signIn(email("alice")).user());

        assertThat(toolbox.proposeRequest(itServiceKey, fieldsType, "動かない", null, null))
                .startsWith("入力が正しくありません");
        assertThat(toolbox.proposeRequest(itServiceKey, "not-an-id", "動かない", null, null))
                .startsWith("入力が正しくありません");
        assertThat(toolbox.proposeRequest(itServiceKey, UUID.randomUUID().toString(), "動かない", "", Map.of()))
                .contains("見つかりません");
        assertThat(toolbox.proposals()).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-224", value = "AI アシスタントは、お客様には返信できる依頼への公開の返信の案だけを見せ、社内メモの案はスタッフにだけ見せる")
    void proposesRepliesOnlyWhereTheAskerMayReply() {
        String key = submit();
        AssistantTools.Toolbox staff = tools.forAsker(signIn(email("agent")).user());
        assertThat(staff.proposeReply(key, "回線業者に連絡済み", true)).contains("返信は送られません");
        assertThat(tools.forAsker(signIn(email("bob")).user()).proposeReply(key, "横から", false))
                .contains("見つかりません");
        AssistantTools.Toolbox reporter = tools.forAsker(signIn(email("alice")).user());

        assertThat(reporter.proposeReply(" " + key + " ", " 再起動しました ", false)).contains("返信は送られません");
        assertThat(reporter.proposeReply(key, "メモ", true)).isEqualTo("社内メモは担当者だけが書けます。");
        assertThat(reporter.proposeReply(key, " ", false)).startsWith("入力が正しくありません");
        assertThat(reporter.proposals())
                .containsExactly(
                        new Proposal.Reply(RequestKey.parse(key), "VPN が切れる " + stamp, "再起動しました", false, false));
        assertThat(staff.proposals())
                .containsExactly(
                        new Proposal.Reply(RequestKey.parse(key), "VPN が切れる " + stamp, "回線業者に連絡済み", true, true));
    }

    @Test
    @Requirement(id = "R69-0-224")
    void aCustomerCannotBeOfferedAReplyToAClosedRequest() {
        String key = submit();
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(transition(key, "CLOSED", admin)).hasStatusOk();

        assertThat(tools.forAsker(signIn(email("alice")).user()).proposeReply(key, "まだ動かない", false))
                .isEqualTo("この依頼には、いまは返信できません。");
        assertThat(tools.forAsker(signIn(email("agent")).user()).proposeReply(key, "完了しました", false))
                .contains("返信は送られません");
    }

    @Test
    @Requirement(id = "R69-0-225", value = "AI アシスタントが 1 回の答えで見せる依頼や返信の案は 3 件まで")
    void showsAtMostThreeProposalsInOneAnswer() {
        String key = submit();
        AssistantTools.Toolbox reporter = tools.forAsker(signIn(email("alice")).user());
        for (int i = 0; i < Proposal.MAX_PER_ANSWER; i++) {
            assertThat(reporter.proposeReply(key, "返信 " + i, false)).contains("返信は送られません");
        }

        assertThat(reporter.proposeReply(key, "もう 1 件", false)).isEqualTo("1 回の答えで見せられる案は 3 件までです。");
        assertThat(reporter.proposeRequest(itServiceKey, typeId, "もう 1 件", null, null))
                .isEqualTo("1 回の答えで見せられる案は 3 件までです。");
        assertThat(reporter.proposals()).hasSize(Proposal.MAX_PER_ANSWER);
    }

    @Test
    @Requirement(id = "R69-0-223")
    void proposesAReplyWhenClaudeAsksForIt() {
        String key = submit();

        Answer proposed =
                ask(email("alice"), ClaudeAgent.PROPOSE_REPLY, "{\"key\": \"" + key + "\", \"body\": \"直りました\"}");

        assertThat(proposed.text()).isEqualTo("答え: 返信の案を利用者に見せました。利用者が確かめて送るまで、返信は送られません。");
        assertThat(proposed.proposals())
                .containsExactly(new Proposal.Reply(RequestKey.parse(key), "VPN が切れる " + stamp, "直りました", false, false));
    }

    @Test
    @Requirement(
            id = "R64-3-1",
            value = "AI アシスタントは、スタッフの読める配布ファイルを題名・ファイル名・中身 (PDF とテキスト) で探し、出典として配布ファイルの画面を示す。お客様には使わせない")
    void searchesTheServiceFilesStaffReadIncludingThoseInPdfs() throws IOException {
        String ledger = serviceFile("ledger.txt", "text/plain", ("回線の台帳 " + stamp).getBytes(StandardCharsets.UTF_8));
        serviceFile("manual.pdf", "application/pdf", pdf("Router reset " + stamp));
        serviceFile("photo.png", "image/png", ("photo " + stamp).getBytes(StandardCharsets.UTF_8));
        serviceFile("sjis.txt", "text/plain", ("経路の一覧 " + stamp).getBytes(Charset.forName("windows-31j")));

        Answer staff = ask(email("agent"), ClaudeAgent.SEARCH_SERVICE_FILES, "{\"query\": \"台帳 " + stamp + "\"}");
        String customer = tools.forAsker(signIn(email("alice")).user()).searchServiceFiles(stamp);
        AssistantTools.Toolbox toolbox = tools.forAsker(signIn(email("agent")).user());

        assertThat(staff.text())
                .contains("[1] ledger.txt (サービス " + itServiceKey + " 回線、ファイル ledger.txt)\n回線の台帳 " + stamp);
        assertThat(staff.found())
                .containsExactly(
                        new SearchResult(1, "SERVICE_FILE:" + ledger, "ledger.txt", "/service-files/" + itServiceKey));
        assertThat(toolbox.searchServiceFiles("reset " + stamp))
                .contains("manual.pdf")
                .contains("Router reset " + stamp)
                .doesNotContain("ledger");
        assertThat(toolbox.searchServiceFiles("経路の一覧 " + stamp)).contains("sjis.txt");
        assertThat(toolbox.searchServiceFiles("photo.png")).contains("(中身を読めないファイルです)");
        assertThat(toolbox.searchServiceFiles("無い言葉 " + stamp)).isEqualTo("該当する配布ファイルはありません。");
        assertThat(customer).isEqualTo("担当者だけが使えます。");
    }

    @Test
    @Requirement(id = "R69-0-398", value = "サービスの配布ファイルは、題名やファイル名に無い、ファイルの中身の言葉でもスタッフが AI アシスタントで探せる")
    void findsAServiceFileByAWordOnlyInItsContent() {
        serviceFile("routes.csv", "application/octet-stream", ("拠点,回線の切替手順 " + stamp).getBytes(StandardCharsets.UTF_8));
        AssistantTools.Toolbox toolbox = tools.forAsker(signIn(email("agent")).user());

        assertThat(toolbox.searchServiceFiles("切替手順 " + stamp))
                .startsWith("[1] routes.csv (サービス " + itServiceKey)
                .contains("回線の切替手順 " + stamp);
        assertThat(toolbox.searchServiceFiles("撤去手順 " + stamp)).isEqualTo("該当する配布ファイルはありません。");
    }

    @Test
    void searchesServiceFilesWithNormalizedLiteralTermsAndAtMostTheResultLimit() {
        for (int i = 0; i <= AssistantTools.RESULT_LIMIT; i++) {
            serviceFile("vpn" + i + ".txt", "text/plain", ("ＶＰＮ_手順 " + stamp).getBytes(StandardCharsets.UTF_8));
        }
        serviceFile("wildcard.txt", "text/plain", ("VPNX手順 " + stamp).getBytes(StandardCharsets.UTF_8));
        serviceFile("slash.txt", "text/plain", ("経路\\表 " + stamp).getBytes(StandardCharsets.UTF_8));
        AssistantTools.Toolbox toolbox = tools.forAsker(signIn(email("agent")).user());

        String found = toolbox.searchServiceFiles("vpn_手順 " + stamp);

        assertThat(found)
                .contains("[" + AssistantTools.RESULT_LIMIT + "] ")
                .doesNotContain("[" + (AssistantTools.RESULT_LIMIT + 1) + "] ")
                .doesNotContain("wildcard.txt")
                .contains("VPN_手順 " + stamp);
        assertThat(toolbox.searchServiceFiles("vpn%手順 " + stamp)).isEqualTo("該当する配布ファイルはありません。");
        assertThat(toolbox.searchServiceFiles("経路\\表 " + stamp)).contains("slash.txt");
        assertThat(toolbox.searchServiceFiles("経路表 " + stamp)).isEqualTo("該当する配布ファイルはありません。");
    }

    @Test
    void tellsTheModelWhenTheKeyIsNotAKey() {
        assertThat(ask(email("alice"), ClaudeAgent.GET_REQUEST, "{\"key\": \"VPN\"}")
                        .text())
                .startsWith("答え: 入力が正しくありません");
    }

    @Test
    void tellsTheModelWhenNothingMatches() {
        String nothing = "見つからない語 " + stamp;

        assertThat(tools.forAsker(signIn(email("alice")).user()).searchArticles(nothing))
                .isEqualTo("該当する記事はありません。");
        assertThat(tools.forAsker(signIn(email("agent")).user()).searchResolvedRequests(nothing))
                .isEqualTo("該当する解決済みの依頼はありません。");
    }

    @Test
    void clipsOnlyTextsLongerThanTheLimit() {
        String key = submit();
        String fits = "あ".repeat(AssistantTools.TEXT_LIMIT);
        String tooLong = "い".repeat(AssistantTools.TEXT_LIMIT + 1);
        assertThat(comment(key, fits, false)).hasStatus(HttpStatus.CREATED);
        assertThat(comment(key, tooLong, false)).hasStatus(HttpStatus.CREATED);

        String text = tools.forAsker(signIn(email("alice")).user()).getRequest(key);

        assertThat(text)
                .contains("担当者: " + fits + "\n")
                .contains("担当者: " + "い".repeat(AssistantTools.TEXT_LIMIT) + "…")
                .doesNotContain(fits + "…")
                .doesNotContain(tooLong);
    }

    @Test
    @Requirement(id = "R69-0-222")
    void citesARequestOnceWhenItIsReadTwice() {
        String key = submit();
        AssistantTools.Toolbox toolbox = tools.forAsker(signIn(email("alice")).user());

        String first = toolbox.getRequest(key);
        String second = toolbox.getRequest(" " + key + " ");

        assertThat(first).startsWith("[1]");
        assertThat(second).startsWith("[1]");
        assertThat(toolbox.found()).extracting(SearchResult::n).containsExactly(1);
    }

    @Test
    void runsTheToolsClaudeAsksForAndSendsTheResultsBack() throws IOException {
        String key = submit();
        List<String> bodies = new CopyOnWriteArrayList<>();
        List<String> keys = new CopyOnWriteArrayList<>();
        HttpServer anthropic = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        anthropic.createContext("/", exchange -> {
            keys.add(String.valueOf(exchange.getRequestHeaders().getFirst(ClaudeAgent.API_KEY_HEADER)) + " "
                    + exchange.getRequestHeaders().containsKey("Authorization"));
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] events = (bodies.size() == 1 ? TOOL_USE : ANSWER).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(HttpStatus.OK.value(), events.length);
            exchange.getResponseBody().write(events);
            exchange.close();
        });
        anthropic.start();
        try {
            ClaudeAgent claude = new ClaudeAgent(
                    tools,
                    "",
                    "test-key",
                    "claude-sonnet-5-5",
                    "http://127.0.0.1:" + anthropic.getAddress().getPort());
            Recorder recorder = new Recorder();

            claude.run(
                    signIn(email("alice")).user(),
                    List.of(new ConversationTurn(ConversationTurn.Speaker.USER, "私の依頼は?")),
                    recorder);

            assertThat(bodies).hasSize(2);
            assertThat(keys).containsExactly("test-key false", "test-key false");
            assertThat(String.join("", recorder.texts)).isEqualTo("依頼は 1 件です。");
            assertThat(bodies.getFirst())
                    .contains("\"model\":\"claude-sonnet-5-5\"")
                    .contains("\"name\":\"list_my_requests\"")
                    .contains("サービスデスクの AI アシスタント")
                    .contains("私の依頼は?");
            assertThat(bodies.getLast()).contains("tool_result").contains(key + " VPN が切れる " + stamp);
        } finally {
            anthropic.stop(0);
        }
    }

    private static final String TOOL_USE = """
            event: message_start
            data: {"type":"message_start","message":{"id":"msg_1","type":"message","role":"assistant","model":"claude-sonnet-5-5","content":[],"stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":1}}}

            event: content_block_start
            data: {"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"toolu_1","name":"list_my_requests","input":{}}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"input_json_delta","partial_json":"{}"}}

            event: content_block_stop
            data: {"type":"content_block_stop","index":0}

            event: message_delta
            data: {"type":"message_delta","delta":{"stop_reason":"tool_use","stop_sequence":null},"usage":{"output_tokens":5}}

            event: message_stop
            data: {"type":"message_stop"}

            """;

    private static final String ANSWER = """
            event: message_start
            data: {"type":"message_start","message":{"id":"msg_2","type":"message","role":"assistant","model":"claude-sonnet-5-5","content":[],"stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":20,"output_tokens":1}}}

            event: content_block_start
            data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"依頼は "}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"1 件です。"}}

            event: content_block_stop
            data: {"type":"content_block_stop","index":0}

            event: message_delta
            data: {"type":"message_delta","delta":{"stop_reason":"end_turn","stop_sequence":null},"usage":{"output_tokens":5}}

            event: message_stop
            data: {"type":"message_stop"}

            """;

    @Test
    void sendsTheInstructionsAndTheConversationInOrder() {
        List<Message> messages = ClaudeAgent.messages(List.of(
                new ConversationTurn(ConversationTurn.Speaker.USER, "VPN"),
                new ConversationTurn(ConversationTurn.Speaker.ASSISTANT, "どこからですか"),
                new ConversationTurn(ConversationTurn.Speaker.USER, "社外から")));

        assertThat(messages)
                .extracting(Message::getMessageType)
                .containsExactly(MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT, MessageType.USER);
        assertThat(messages.getFirst().getText()).isEqualTo(ClaudeAgent.INSTRUCTIONS);
        assertThat(messages.getLast().getText()).isEqualTo("社外から");
    }

    @Test
    void callsTheFoundryResourceWhenOneIsNamed() {
        assertThat(ClaudeAgent.endpoint("my-itsm-ai", ""))
                .isEqualTo("https://my-itsm-ai.services.ai.azure.com/anthropic");
        assertThat(ClaudeAgent.endpoint("", "http://127.0.0.1:8089")).isEqualTo("http://127.0.0.1:8089");
        assertThat(ClaudeAgent.endpoint("", "")).isEmpty();
        assertThatThrownBy(() -> ClaudeAgent.endpoint("evil.example/x?", "")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ClaudeAgent.endpoint("-ai", "")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void connectsToFoundryWithTheResourceAndKey() {
        ClaudeAgent foundry = new ClaudeAgent(tools, "my-itsm-ai", "azure-key", "claude-sonnet-5-5", "");

        assertThat(foundry.isConnected()).isTrue();
    }

    @Test
    @Requirement(id = "R69-0-226")
    void isNotConnectedWithoutAnApiKey() {
        ClaudeAgent unconnected = new ClaudeAgent(tools, "", " ", "claude-sonnet-5-5", "");

        assertThat(unconnected.isConnected()).isFalse();
        assertThatThrownBy(() -> unconnected.run(signIn(email("alice")).user(), List.of(), new Recorder()))
                .isInstanceOf(IllegalStateException.class);
    }

    private Answer ask(String email, String tool, String arguments) {
        SignedInUser asker = signIn(email);
        ToolCallingModel model = new ToolCallingModel(tool, arguments);
        ClaudeAgent claude = new ClaudeAgent(
                tools,
                new ClaudeAgent.Connection(
                        model, ToolCallingChatOptions.builder().build()));
        Recorder recorder = new Recorder();

        assertThat(claude.isConnected()).isTrue();
        claude.run(asker.user(), List.of(new ConversationTurn(ConversationTurn.Speaker.USER, "教えて")), recorder);

        assertThat(model.offered)
                .startsWith(
                        ClaudeAgent.SEARCH_ARTICLES,
                        ClaudeAgent.GET_REQUEST,
                        ClaudeAgent.LIST_MY_REQUESTS,
                        ClaudeAgent.LIST_REQUEST_FORMS,
                        ClaudeAgent.PROPOSE_REQUEST,
                        ClaudeAgent.PROPOSE_REPLY);
        assertThat(model.offered.contains(ClaudeAgent.SEARCH_RESOLVED_REQUESTS))
                .isEqualTo(asker.user().role().isStaff());
        assertThat(model.offered.contains(ClaudeAgent.SEARCH_SERVICE_FILES))
                .isEqualTo(asker.user().role().isStaff());
        List<SearchResult> found = recorder.found;
        assertThat(found).isNotNull();
        return new Answer(String.join("", recorder.texts), found == null ? List.of() : found, recorder.proposals);
    }

    private SignedInUser signIn(String email) {
        SignedInUser asker = (SignedInUser) accounts.loadUserByUsername(email);
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(asker, null, asker.getAuthorities()));
        return asker;
    }

    private String email(String who) {
        return "claude." + who + "." + stamp + "@example.com";
    }

    private String article(String title, String audience) {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/articles",
                        Map.of(
                                "title",
                                title,
                                "body",
                                "手順です",
                                "published",
                                true,
                                "audience",
                                audience,
                                "customers",
                                List.of()),
                        agent),
                "$.id");
    }

    private String serviceFile(String name, String type, byte[] content) {
        String attachment = read(
                mvc.post()
                        .uri("/api/attachments")
                        .multipart()
                        .file(new MockMultipartFile("file", name, type, content))
                        .with(admin)
                        .with(csrf())
                        .exchange(),
                "$.id");
        Map<String, Object> body = new HashMap<>();
        body.put("attachmentId", attachment);
        body.put("title", name);
        body.put("kind", "MANUAL");
        body.put("audience", "STAFF");
        body.put("customers", List.of());
        body.put("expiresAt", null);
        return read(post("/api/services/" + itServiceKey + "/files", body, admin), "$.id");
    }

    private static byte[] pdf(String text) throws IOException {
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage();
            pdf.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
                content.beginText();
                content.setFont(embeddedFont(pdf), 12);
                content.newLineAtOffset(50, 700);
                content.showText(text);
                content.endText();
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            pdf.save(bytes);
            return bytes.toByteArray();
        }
    }

    private static PDFont embeddedFont(PDDocument pdf) throws IOException {
        try (InputStream font =
                PDDocument.class.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")) {
            return PDType0Font.load(pdf, Objects.requireNonNull(font));
        }
    }

    private String typeWithRequiredField() {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of(
                                "name",
                                "機器の故障",
                                "description",
                                "壊れた機器",
                                "workCategory",
                                "INCIDENT",
                                "fields",
                                List.of(Map.of(
                                        "label",
                                        "機器",
                                        "kind",
                                        "SELECT",
                                        "required",
                                        true,
                                        "options",
                                        List.of("PC", "プリンター")))),
                        admin),
                "$.id");
    }

    private String submit() {
        return read(
                post(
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
                                List.of()),
                        alice),
                "$.key");
    }

    private MvcTestResult comment(String key, String body, boolean internal) {
        return post(
                "/api/requests/" + key + "/comments",
                Map.of("body", body, "internal", internal, "attachmentIds", List.of()),
                agent);
    }

    private record Answer(String text, List<SearchResult> found, List<Proposal> proposals) {}

    private static final class ToolCallingModel implements ChatModel {

        private final String tool;
        private final String arguments;
        private List<String> offered = List.of();

        private ToolCallingModel(String tool, String arguments) {
            this.tool = tool;
            this.arguments = arguments;
        }

        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            throw new UnsupportedOperationException("the assistant streams");
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            if (prompt.getInstructions().getLast() instanceof ToolResponseMessage answered) {
                return Flux.just(
                                response(new AssistantMessage("答え: ")),
                                response(new AssistantMessage(
                                        answered.getResponses().getFirst().responseData())),
                                new ChatResponse(List.of()))
                        .subscribeOn(Schedulers.boundedElastic());
            }
            List<ToolCallback> callbacks =
                    prompt.getOptions() instanceof ToolCallingChatOptions options ? options.getToolCallbacks() : null;
            offered = callbacks == null
                    ? List.of()
                    : callbacks.stream()
                            .map(callback -> callback.getToolDefinition().name())
                            .toList();
            return Flux.just(response(AssistantMessage.builder()
                            .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", tool, arguments)))
                            .build()))
                    .subscribeOn(Schedulers.boundedElastic());
        }

        private static ChatResponse response(AssistantMessage message) {
            return new ChatResponse(List.of(new Generation(message)));
        }
    }

    private static final class Recorder implements AssistantAgent.Listener {

        private final List<String> texts = new ArrayList<>();
        private @Nullable List<SearchResult> found;
        private List<Proposal> proposals = List.of();

        @Override
        public void proposed(List<Proposal> made) {
            proposals = made;
        }

        @Override
        public void text(String delta) {
            texts.add(delta);
        }

        @Override
        public void searched(List<SearchResult> results) {
            found = results;
        }
    }
}
