package com.example.backend.integration.assistant.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.integration.assistant.domain.SourceFileId;
import com.example.backend.platform.identity.domain.UserId;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SnowflakeFilesTest {

    private static final UserId ALICE = new UserId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));
    private static final SourceFileId FILE = new SourceFileId("0f".repeat(32));

    private final JsonMapper json = JsonMapper.builder().build();
    private final List<JsonNode> posted = new ArrayList<>();
    private final List<String> fetched = new ArrayList<>();
    private HttpServer server;
    private String pem = "";
    private String link = "\"https://files.example/presigned\"";
    private int status = 200;

    @BeforeEach
    void start() throws IOException, NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder()
                        .encodeToString(generator.generateKeyPair().getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/v2/statements", this::answer);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void isConnectedOnlyWithAnAccount() {
        assertThat(files("").isConnected()).isFalse();
        assertThat(files("myorg-myaccount").isConnected()).isTrue();
    }

    @Test
    void namesTheEndUserBeforeAskingForTheLinkAsTheAppUser() {
        assertThat(files("myorg-myaccount").linkFor(ALICE, FILE))
                .contains(URI.create("https://files.example/presigned"));

        JsonNode request = posted.getFirst();
        assertThat(request.path("statement").asString())
                .isEqualTo("CALL SET_SYS_CONTEXT('SNOWFLAKE$SESSION_ATTRIBUTES', 'end_user_id', '" + ALICE.value()
                        + "');\nCALL AGENT.OPEN_DOCUMENT('" + FILE.value() + "');");
        assertThat(request.path("parameters").path("MULTI_STATEMENT_COUNT").asString())
                .isEqualTo("2");
        assertThat(request.path("role").asString()).isEqualTo("ASSISTANT_APP");
        assertThat(request.path("warehouse").asString()).isEqualTo("ASSISTANT_WH");
        assertThat(request.path("database").asString()).isEqualTo("ITSM_ASSISTANT");
        assertThat(request.path("timeout").asLong()).isEqualTo(30);
        assertThat(fetched).containsExactly("/api/v2/statements/second");
    }

    @Test
    void findsNoLinkWhenSnowflakeRefuses() {
        link = "null";
        assertThat(files("myorg-myaccount").linkFor(ALICE, FILE)).isEqualTo(Optional.empty());
        link = "\"http://files.example/plain\"";
        assertThat(files("myorg-myaccount").linkFor(ALICE, FILE)).isEqualTo(Optional.empty());
    }

    @Test
    void failsWithSnowflakesMessage() {
        status = 422;
        assertThatThrownBy(() -> files("myorg-myaccount").linkFor(ALICE, FILE))
                .isInstanceOf(SnowflakeFailedException.class)
                .hasMessage("Snowflake answered 422: SQL compilation error");
    }

    @Test
    void failsWhenSnowflakeCannotBeReached() {
        server.stop(0);
        assertThatThrownBy(() -> files("myorg-myaccount").linkFor(ALICE, FILE))
                .isInstanceOf(SnowflakeFailedException.class)
                .hasMessageStartingWith("Snowflake could not be reached");
    }

    @Test
    void stopsWhenInterrupted() {
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> files("myorg-myaccount").linkFor(ALICE, FILE))
                    .isInstanceOf(SnowflakeFailedException.class)
                    .hasMessage("the request to Snowflake was interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    private SnowflakeFiles files(String account) {
        return new SnowflakeFiles(
                json,
                Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC),
                account,
                "ITSM_APP",
                pem,
                "ASSISTANT_APP",
                "ASSISTANT_WH",
                "ITSM_ASSISTANT",
                "http://localhost:" + server.getAddress().getPort());
    }

    private void answer(HttpExchange exchange) throws IOException {
        assertThat(exchange.getRequestHeaders().getFirst("X-Snowflake-Authorization-Token-Type"))
                .isEqualTo("KEYPAIR_JWT");
        assertThat(exchange.getRequestHeaders().getFirst("Authorization")).startsWith("Bearer ey");
        String body;
        if (exchange.getRequestMethod().equals("POST")) {
            posted.add(json.readTree(exchange.getRequestBody().readAllBytes()));
            body = "{\"statementHandles\":[\"first\",\"second\"]}";
        } else {
            fetched.add(exchange.getRequestURI().getPath());
            body = "{\"data\":[[" + link + "]]}";
        }
        if (status != 200) {
            body = "{\"message\":\"SQL compilation error\"}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
