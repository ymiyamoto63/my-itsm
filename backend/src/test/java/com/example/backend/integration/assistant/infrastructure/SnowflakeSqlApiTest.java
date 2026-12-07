package com.example.backend.integration.assistant.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.integration.assistant.domain.AudienceKey;
import com.example.backend.integration.assistant.domain.Entitlement;
import com.example.backend.integration.assistant.domain.KnowledgeDocument;
import com.example.backend.integration.assistant.domain.SyncPlan;
import com.example.backend.platform.identity.domain.UserId;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SnowflakeSqlApiTest {

    private static final Instant NOW = Instant.parse("2026-12-07T00:00:00Z");
    private static final UserId ALICE = new UserId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));

    private final JsonMapper json = JsonMapper.builder().build();
    private final List<JsonNode> statements = new ArrayList<>();
    private final List<String> tokens = new ArrayList<>();
    private final AtomicInteger stillRunning = new AtomicInteger();
    private final List<Duration> pauses = new ArrayList<>();
    private KeyPair keys;
    private HttpServer server;
    private int failWith;

    @BeforeEach
    void start() throws IOException, NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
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
        assertThat(api("").isConnected()).isFalse();
        assertThat(api("myorg-myaccount").isConnected()).isTrue();
    }

    @Test
    void narrowsBeforeItWidens() {
        KnowledgeDocument document = new KnowledgeDocument(
                "ARTICLE:1",
                "VPN",
                "/portal/NET/articles/1",
                Set.of(new AudienceKey("DEPT:d1")),
                true,
                List.of("一", "二"));
        Entitlement granted = new Entitlement(ALICE, new AudienceKey("SERVICE:net"), LocalDate.of(2027, 3, 31));
        Entitlement revoked = new Entitlement(ALICE, new AudienceKey("DEPT:d1"), null);

        api("myorg-myaccount")
                .apply(new SyncPlan(List.of(revoked), List.of("ARTICLE:0"), List.of(document), List.of(granted)));

        assertThat(statements)
                .extracting(SnowflakeSqlApiTest::verbAndTable)
                .containsExactly(
                        "DELETE SECURITY.ENTITLEMENTS",
                        "DELETE KNOWLEDGE.DOCUMENTS",
                        "DELETE KNOWLEDGE.DOCUMENT_CHUNKS",
                        "MERGE KNOWLEDGE.DOCUMENTS",
                        "DELETE KNOWLEDGE.DOCUMENT_CHUNKS",
                        "INSERT KNOWLEDGE.DOCUMENT_CHUNKS",
                        "INSERT KNOWLEDGE.DOCUMENT_CHUNKS",
                        "MERGE SECURITY.ENTITLEMENTS");
        assertThat(binding(0, "3")).isEqualTo("DEPT:d1");
        assertThat(binding(0, "2")).isEqualTo("ITSM_APP");
        assertThat(binding(3, "5")).isEqualTo("[\"DEPT:d1\"]");
        assertThat(statements.get(3).path("bindings").path("6").path("type").asString())
                .isEqualTo("BOOLEAN");
        assertThat(binding(6, "2")).isEqualTo("2");
        assertThat(binding(6, "3")).isEqualTo("二");
        assertThat(binding(7, "1")).isEqualTo(ALICE.value().toString());
        assertThat(binding(7, "4")).isEqualTo("2027-03-31");
        assertThat(binding(7, "5")).isEqualTo("2026-12-07");
        assertThat(binding(3, "7")).isEqualTo(NOW.toString());
        assertThat(statements.getFirst().path("role").asString()).isEqualTo("ASSISTANT_SYNC");
        assertThat(statements.getFirst().path("database").asString()).isEqualTo("ITSM_ASSISTANT");
    }

    @Test
    void signsInWithAKeyPairToken() throws Exception {
        api("myorg.myaccount")
                .apply(new SyncPlan(
                        List.of(new Entitlement(ALICE, AudienceKey.PUBLIC, null)), List.of(), List.of(), List.of()));

        List<String> token =
                Pattern.compile("\\.").splitAsStream(tokens.getFirst()).toList();
        JsonNode claims = json.readTree(Base64.getUrlDecoder().decode(token.get(1)));
        String fingerprint = "SHA256:"
                + Base64.getEncoder()
                        .encodeToString(java.security.MessageDigest.getInstance("SHA-256")
                                .digest(keys.getPublic().getEncoded()));
        assertThat(claims.path("sub").asString()).isEqualTo("MYORG-MYACCOUNT.ITSM_SYNC");
        assertThat(claims.path("iss").asString()).isEqualTo("MYORG-MYACCOUNT.ITSM_SYNC." + fingerprint);
        assertThat(claims.path("iat").asLong()).isEqualTo(NOW.getEpochSecond());
        assertThat(claims.path("exp").asLong())
                .isEqualTo(NOW.plus(SnowflakeJwt.LIFETIME).getEpochSecond());
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initVerify(keys.getPublic());
        signature.update((token.get(0) + "." + token.get(1)).getBytes(StandardCharsets.US_ASCII));
        assertThat(signature.verify(Base64.getUrlDecoder().decode(token.get(2))))
                .isTrue();
    }

    @Test
    void waitsForAStatementThatIsStillRunning() {
        stillRunning.set(1);

        api("myorg-myaccount")
                .apply(new SyncPlan(
                        List.of(new Entitlement(ALICE, AudienceKey.PUBLIC, null)), List.of(), List.of(), List.of()));

        assertThat(statements).hasSize(1);
        assertThat(stillRunning.get()).isZero();
        assertThat(pauses).containsExactly(SnowflakeSqlApi.POLL_INTERVAL);
    }

    @Test
    void doesNotPauseWhenTheStatementFinishesAtOnce() {
        api("myorg-myaccount")
                .apply(new SyncPlan(
                        List.of(new Entitlement(ALICE, AudienceKey.PUBLIC, null)), List.of(), List.of(), List.of()));

        assertThat(pauses).isEmpty();
    }

    @Test
    void givesUpOnAStatementThatKeepsRunning() {
        stillRunning.set(SnowflakeSqlApi.MAX_POLLS + 1);

        assertThatThrownBy(() -> api("myorg-myaccount")
                        .apply(new SyncPlan(List.of(), List.of("ARTICLE:0"), List.of(), List.of())))
                .hasMessage("Snowflake answered 202: (no message)");
        assertThat(pauses).hasSize(SnowflakeSqlApi.MAX_POLLS);
    }

    @Test
    void stopsWhenTheThreadIsInterrupted() {
        SnowflakeSqlApi api = api("myorg-myaccount");
        SyncPlan plan = new SyncPlan(List.of(), List.of("ARTICLE:0"), List.of(), List.of());

        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> api.apply(plan)).hasMessage("the request to Snowflake was interrupted");
        } finally {
            assertThat(Thread.interrupted()).isTrue();
        }
    }

    @Test
    void failsWhenSnowflakeRefusesAStatement() {
        failWith = 422;

        assertThatThrownBy(() -> api("myorg-myaccount")
                        .apply(new SyncPlan(List.of(), List.of("ARTICLE:0"), List.of(), List.of())))
                .hasMessage("Snowflake answered 422: SQL compilation error");
    }

    @Test
    void refusesAKeyThatIsNotAnRsaPrivateKey() {
        assertThatThrownBy(() -> new SnowflakeJwt("a", "u", "not a key", json))
                .hasMessageContaining("Snowflake private key");
    }

    private SnowflakeSqlApi api(String account) {
        return new SnowflakeSqlApi(
                json,
                Clock.fixed(NOW, ZoneOffset.UTC),
                new CountingPause(),
                account,
                "ITSM_SYNC",
                pem(),
                "ASSISTANT_SYNC",
                "ASSISTANT_WH",
                "ITSM_ASSISTANT",
                "ITSM_APP",
                "http://localhost:" + server.getAddress().getPort());
    }

    private String pem() {
        return "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
    }

    private static String verbAndTable(JsonNode statement) {
        List<String> words = Pattern.compile("\\s+")
                .splitAsStream(statement.path("statement").asString().strip())
                .toList();
        return words.get(0) + " " + words.get(2);
    }

    private String binding(int statement, String position) {
        return statements
                .get(statement)
                .path("bindings")
                .path(position)
                .path("value")
                .asString();
    }

    private void answer(HttpExchange exchange) throws IOException {
        tokens.add(exchange.getRequestHeaders().getFirst("Authorization").substring("Bearer ".length()));
        assertThat(exchange.getRequestHeaders().getFirst("X-Snowflake-Authorization-Token-Type"))
                .isEqualTo("KEYPAIR_JWT");
        if (exchange.getRequestMethod().equals("POST")) {
            statements.add(json.readTree(exchange.getRequestBody().readAllBytes()));
        }
        int status = 200;
        String body = "{\"message\":\"Statement executed successfully.\"}";
        if (failWith != 0) {
            status = failWith;
            body = "{\"message\":\"SQL compilation error\"}";
        } else if (stillRunning.getAndUpdate(left -> Math.max(0, left - 1)) > 0) {
            status = 202;
            body = "{\"statementHandle\":\"handle-1\"}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private final class CountingPause extends Pause {

        @Override
        void pause(Duration duration) {
            if (pauses.size() >= SnowflakeSqlApi.MAX_POLLS) {
                throw new IllegalStateException("paused too often");
            }
            pauses.add(duration);
        }
    }
}
