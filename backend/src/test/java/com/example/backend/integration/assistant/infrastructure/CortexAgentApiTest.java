package com.example.backend.integration.assistant.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.integration.assistant.application.AssistantAgent;
import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.SearchResult;
import com.example.backend.platform.identity.domain.UserId;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CortexAgentApiTest {

    private static final UserId ALICE = new UserId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));
    private static final List<ConversationTurn> CONVERSATION = List.of(
            new ConversationTurn(ConversationTurn.Speaker.USER, "VPN"),
            new ConversationTurn(ConversationTurn.Speaker.ASSISTANT, "どの VPN ですか"),
            new ConversationTurn(ConversationTurn.Speaker.USER, "社外から"));

    private final JsonMapper json = JsonMapper.builder().build();
    private final List<JsonNode> bodies = new ArrayList<>();
    private final List<String> paths = new ArrayList<>();
    private final List<String> roles = new ArrayList<>();
    private final List<String> accepts = new ArrayList<>();
    private HttpServer server;
    private String pem = "";
    private int status = 200;
    private String stream = "";

    @BeforeEach
    void start() throws IOException, NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder()
                        .encodeToString(generator.generateKeyPair().getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/v2/databases", this::answer);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void isConnectedOnlyWithAnAccount() {
        assertThat(api("").isConnected()).isFalse();
        assertThat(api("myorg-myaccount").isConnected()).isTrue();
    }

    @Test
    void runsTheAgentAsTheEndUserAndStreamsTheTextAndTheSearchResults() {
        stream = """
                event: response.status
                data: {"status":"planning","message":"考えています"}

                event: response.tool_use
                data: {"name":"search_knowledge","input":{"query":"VPN 社外"}}

                event: response.tool_result
                data: {"name":"search_knowledge","content":[{"type":"json","json":{"results":[{"n":1,"document_id":"ARTICLE:1","title":"社外から VPN につなぐ","path":"/portal/NET/articles/1","excerpt":"…"}]}}]}

                event: response.tool_result
                data: {"name":"other_tool","content":[{"type":"json","json":{"results":[{"n":9,"document_id":"X","title":"別","path":"/x"}]}}]}

                event: response.text.delta
                data: {"content_index":1,"text":"証明書を入れ直してください"}

                event: response.text.delta
                data: {"content_index":1,
                data: "text":" [1]"}

                event: response
                data: {"role":"assistant"}

                event: done
                data: [DONE]
                """;
        Recorder recorder = new Recorder();

        api("myorg-myaccount").run(ALICE, CONVERSATION, recorder);

        assertThat(recorder.text).hasToString("証明書を入れ直してください [1]");
        assertThat(recorder.results)
                .containsExactly(new SearchResult(1, "ARTICLE:1", "社外から VPN につなぐ", "/portal/NET/articles/1"));
        assertThat(paths).containsExactly("/api/v2/databases/ITSM_ASSISTANT/schemas/AGENT/agents/ASSISTANT:run");
        assertThat(roles).containsExactly("ASSISTANT_APP");
        assertThat(accepts).containsExactly("text/event-stream");
        JsonNode body = bodies.getFirst();
        assertThat(body.path("stream").asBoolean()).isTrue();
        JsonNode endUser = body.path("variables").path("end_user_id");
        assertThat(endUser.path("value").asString()).isEqualTo(ALICE.value().toString());
        assertThat(endUser.path("type").asString()).isEqualTo("string");
        assertThat(endUser.path("is_immutable_session_attribute").asBoolean()).isTrue();
        assertThat(body.path("messages")).hasSize(3);
        assertThat(body.path("messages").get(1).path("role").asString()).isEqualTo("assistant");
        assertThat(body.path("messages")
                        .get(2)
                        .path("content")
                        .get(0)
                        .path("text")
                        .asString())
                .isEqualTo("社外から");
    }

    @Test
    void failsWhenTheAgentReportsAnError() {
        stream = """
                event: response.text.delta
                data: {"text":"途中"}

                event: error
                data: {"code":"399504","message":"budget exceeded"}
                """;

        assertThatThrownBy(() -> api("myorg-myaccount").run(ALICE, CONVERSATION, new Recorder()))
                .hasMessageContaining("budget exceeded");
    }

    @Test
    void failsWhenSnowflakeRefusesTheRun() {
        status = 403;
        stream = "{\"message\":\"no access\"}";

        assertThatThrownBy(() -> api("myorg-myaccount").run(ALICE, CONVERSATION, new Recorder()))
                .hasMessageContaining("403")
                .hasMessageContaining("no access");
    }

    @Test
    void stopsWhenTheThreadIsInterrupted() {
        CortexAgentApi api = api("myorg-myaccount");

        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> api.run(ALICE, CONVERSATION, new Recorder()))
                    .hasMessage("the request to Snowflake was interrupted");
        } finally {
            assertThat(Thread.interrupted()).isTrue();
        }
    }

    private CortexAgentApi api(String account) {
        return new CortexAgentApi(
                json,
                Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC),
                account,
                "ITSM_APP",
                pem,
                "ASSISTANT_APP",
                "ITSM_ASSISTANT",
                "AGENT.ASSISTANT",
                "http://localhost:" + server.getAddress().getPort());
    }

    private void answer(HttpExchange exchange) throws IOException {
        paths.add(exchange.getRequestURI().getPath());
        roles.add(exchange.getRequestHeaders().getFirst("X-Snowflake-Role"));
        accepts.add(exchange.getRequestHeaders().getFirst("Accept"));
        bodies.add(json.readTree(exchange.getRequestBody().readAllBytes()));
        byte[] response = stream.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", status == 200 ? "text/event-stream" : "application/json");
        exchange.sendResponseHeaders(status, response.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(response);
        }
    }

    private static final class Recorder implements AssistantAgent.Listener {

        private final StringBuilder text = new StringBuilder();
        private final List<SearchResult> results = new ArrayList<>();

        @Override
        public void text(String delta) {
            text.append(delta);
        }

        @Override
        public void searched(List<SearchResult> found) {
            results.addAll(found);
        }
    }
}
