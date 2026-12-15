package com.example.backend.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ApiTokenApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor agent;
    private String agentEmail = "";

    @BeforeEach
    void setUp() {
        agentEmail = "token.agent" + RUNS.incrementAndGet() + "." + System.nanoTime() + "@example.com";
        agent = signedIn(agentEmail, "トークン 担当", "AGENT");
    }

    @Test
    @Requirement(id = "R69-0-167", value = "API トークンは作った本人の権限で API を呼べ、秘密の値は作ったときだけ見せ、取り消すと使えなくなる")
    void aTokenActsAsItsOwnerUntilRevoked() {
        MvcTestResult issued = post("/api/account/tokens", Map.of("name", " 監視ツール "), agent);
        assertThat(issued).hasStatus(HttpStatus.CREATED);
        String secret = read(issued, "$.secret");
        String id = read(issued, "$.token.id");
        assertThat(secret).matches("mitsm_[A-Za-z0-9_-]{43}");
        assertThat(get("/api/account/tokens", agent)).bodyJson().isLenientlyEqualTo("""
                [{"name": "監視ツール", "lastUsedAt": null}]
                """);
        assertThat(get("/api/account/tokens", agent)).bodyJson().doesNotHavePath("$[0].secret");

        assertThat(mvc.get().uri("/api/staff").header(HttpHeaders.AUTHORIZATION, "Bearer " + secret))
                .hasStatusOk();
        assertThat(get("/api/account/tokens", agent))
                .bodyJson()
                .extractingPath("$[0].lastUsedAt")
                .isNotNull();

        assertThat(delete("/api/account/tokens/" + id, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(withToken(secret, "/api/staff")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/account/tokens", agent)).bodyJson().isEqualTo("[]");
    }

    @Test
    @Requirement(id = "R69-0-167")
    void aTokenChangesDataWithoutACsrfToken() {
        RequestPostProcessor admin = signedIn("token.writer@example.com", "書き込む管理者", "ADMIN");
        String secret = read(post("/api/account/tokens", Map.of("name", "同期"), admin), "$.secret");

        assertThat(mvc.post()
                        .uri("/api/organizations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secret)
                        .contentType("application/json")
                        .content("{\"name\": \"トークンの会社 " + System.nanoTime() + "\"}"))
                .hasStatus(HttpStatus.CREATED);
        assertThat(mvc.post()
                        .uri("/api/organizations")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + read(post("/api/account/tokens", Map.of("name", "担当"), agent), "$.secret"))
                        .contentType("application/json")
                        .content("{\"name\": \"担当者の会社\"}"))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-170", value = "API トークンではトークンの管理とログイン中の人の確認ができず、止めたアカウントのトークンは使えない")
    void aTokenCannotManageTheAccount() {
        String secret = read(post("/api/account/tokens", Map.of("name", "CI"), agent), "$.secret");

        assertThat(withToken(secret, "/api/account/tokens")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(withToken(secret, "/api/auth/me")).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-170")
    void unknownTokensAndTokensOfDeactivatedUsersAreRejected() {
        RequestPostProcessor admin = signedIn("token.admin@example.com", "管理者", "ADMIN");
        String secret = read(post("/api/account/tokens", Map.of("name", "CI"), agent), "$.secret");

        assertThat(withToken("mitsm_" + "x".repeat(43), "/api/staff")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(withToken(secret.substring("mitsm_".length()), "/api/staff")).hasStatus(HttpStatus.UNAUTHORIZED);
        put(
                "/api/users/" + idOf(agentEmail),
                Map.of("displayName", "トークン 担当", "role", "AGENT", "active", false),
                admin);
        assertThat(withToken(secret, "/api/staff")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-169", value = "1 人が持てる API トークンは期限の切れていないものが 10 個までで、ほかの人のトークンは見えず取り消せない")
    void eachPersonManagesOnlyTheirOwnTokensUpToALimit() {
        RequestPostProcessor other = signedIn("token.other@example.com", "別の人", "CUSTOMER");
        String id = read(post("/api/account/tokens", Map.of("name", "CI"), agent), "$.token.id");

        assertThat(get("/api/account/tokens", other)).bodyJson().isEqualTo("[]");
        assertThat(delete("/api/account/tokens/" + id, other)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/account/tokens/" + UUID.randomUUID(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/account/tokens", Map.of("name", " "), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        for (int i = 1; i < 10; i++) {
            assertThat(post("/api/account/tokens", Map.of("name", "CI " + i), agent))
                    .hasStatus(HttpStatus.CREATED);
        }
        assertThat(post("/api/account/tokens", Map.of("name", "11 本目"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/account/tokens", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-402", value = "API トークンの名前は 100 文字まで")
    void aTokenNameHasAtMostOneHundredCharacters() {
        String longest = "名".repeat(100);

        assertThat(post("/api/account/tokens", Map.of("name", longest + "名"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/account/tokens", Map.of("name", longest), agent)).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get("/api/account/tokens", agent), "$[*].name")).containsExactly(longest);
    }

    @Test
    @Requirement(id = "R69-0-168", value = "API トークンの有効期間は 1〜365 日から選べ、既定は 90 日で、期限が来ると使えない")
    void aTokenLastsTheChosenNumberOfDays() {
        MvcTestResult issued = post("/api/account/tokens", Map.of("name", "30 日", "lifetimeDays", 30), agent);
        String secret = read(issued, "$.secret");
        assertThat(Duration.between(
                        Instant.parse(read(issued, "$.token.createdAt")),
                        Instant.parse(read(issued, "$.token.expiresAt"))))
                .isEqualTo(Duration.ofDays(30));
        assertThat(read(issued, "$.token.scope")).isEqualTo("EVERY_API");
        MvcTestResult standard = post("/api/account/tokens", Map.of("name", "既定"), agent);
        assertThat(Duration.between(
                        Instant.parse(read(standard, "$.token.createdAt")),
                        Instant.parse(read(standard, "$.token.expiresAt"))))
                .isEqualTo(Duration.ofDays(90));

        time.advance(Duration.ofDays(30).minusSeconds(1));
        assertThat(withToken(secret, "/api/staff")).hasStatusOk();
        time.advance(Duration.ofSeconds(1));
        assertThat(withToken(secret, "/api/staff")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-168")
    void aTokenLastsAtMostAYear() {
        assertThat(post("/api/account/tokens", Map.of("name", "0 日", "lifetimeDays", 0), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/account/tokens", Map.of("name", "366 日", "lifetimeDays", 366), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/account/tokens", Map.of("name", "365 日", "lifetimeDays", 365), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/account/tokens", Map.of("name", "1 日", "lifetimeDays", 1), agent))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-169")
    void expiredTokensMakeRoomForNewOnes() {
        for (int i = 0; i < 10; i++) {
            assertThat(post("/api/account/tokens", Map.of("name", "短い " + i, "lifetimeDays", 1), agent))
                    .hasStatus(HttpStatus.CREATED);
        }
        assertThat(post("/api/account/tokens", Map.of("name", "11 本目"), agent)).hasStatus(HttpStatus.BAD_REQUEST);

        time.advance(Duration.ofDays(1));

        assertThat(post("/api/account/tokens", Map.of("name", "11 本目"), agent)).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get("/api/account/tokens", agent), "$[*].name")).containsExactly("11 本目");
    }

    private MvcTestResult withToken(String secret, String uri) {
        return mvc.get()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + secret)
                .exchange();
    }
}
