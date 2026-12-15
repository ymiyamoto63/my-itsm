package com.example.backend.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.util.UriComponentsBuilder;

class OAuthApiTest extends ApiTest {

    private static final String REDIRECT = "http://127.0.0.1:33418/callback";

    private RequestPostProcessor agent;
    private String agentEmail = "";
    private String verifier = "";

    @BeforeEach
    void setUp() {
        agentEmail = "oauth.agent." + UUID.randomUUID() + "@example.com";
        agent = signedIn(agentEmail, "OAuth 担当", "AGENT");
        verifier = UUID.randomUUID() + "-" + UUID.randomUUID();
    }

    @Test
    @Requirement(id = "R69-0-176", value = "AI のエージェントは、MCP サーバーがログインを求める答えから、認可サーバーとその口を見つけられる")
    void anAgentFindsTheAuthorizationServerFromTheToolsEndpoint() {
        MvcTestResult refused = mvc.post()
                .uri("/api/mcp")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();
        assertThat(refused).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(refused.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE))
                .isEqualTo("Bearer resource_metadata=\"" + SITE_URL + ".well-known/oauth-protected-resource/api/mcp\"");

        assertThat(get("/.well-known/oauth-protected-resource/api/mcp", anonymous()))
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"resource": "http://localhost:8080/api/mcp",
                         "authorization_servers": ["http://localhost:8080"]}
                        """);
        assertThat(get("/.well-known/oauth-authorization-server", anonymous()))
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"issuer": "http://localhost:8080",
                         "authorization_endpoint": "http://localhost:8080/oauth/authorize",
                         "token_endpoint": "http://localhost:8080/api/oauth/token",
                         "registration_endpoint": "http://localhost:8080/api/oauth/clients",
                         "code_challenge_methods_supported": ["S256"],
                         "token_endpoint_auth_methods_supported": ["none", "client_secret_post", "client_secret_basic"]}
                        """);
    }

    @Test
    @Requirement(id = "R69-0-172", value = "アプリの接続の画面には、アプリの名前と、許可の答えを返す先を出す")
    void theConsentNamesWhereTheAnswerGoes() {
        String app = "com.example.agent:/callback";
        String client = register("同じ名前", "https://agents.example.net/cb", app);

        assertThat(read(
                        get(
                                "/api/oauth/authorizations?" + authorizeQuery(client, "https://agents.example.net/cb"),
                                agent),
                        "$.redirectsTo"))
                .isEqualTo("agents.example.net");
        assertThat(read(get("/api/oauth/authorizations?" + authorizeQuery(client, app), agent), "$.redirectsTo"))
                .isEqualTo("com.example.agent:");
    }

    @Test
    @Requirement(
            id = "R69-0-171",
            value = "ログインした人がアプリの接続を許可すると、MCP サーバーだけに使える 90 日有効なアプリの名前の API トークンができ、拒むとアプリにコードを渡さない")
    void theSignedInUserLetsAnAgentActAsThem() {
        String client = register("Claude Code", REDIRECT);
        String authorize = authorizeQuery(client, REDIRECT);
        assertThat(get("/api/oauth/authorizations?" + authorize, agent))
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"name": "Claude Code", "redirectsTo": "127.0.0.1"}
                        """);

        URI redirect = decide(authorize, true);
        assertThat(redirect.toString()).startsWith(REDIRECT + "?code=").endsWith("&state=xyz");

        MvcTestResult issued = token(client, codeOf(redirect), REDIRECT, verifier);
        assertThat(issued).hasStatusOk();
        assertThat(issued.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        String accessToken = read(issued, "$.access_token");
        assertThat(read(issued, "$.token_type")).isEqualTo("Bearer");
        assertThat(mvc.post()
                        .uri("/api/mcp")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\",\"params\":{}}"))
                .hasStatusOk();
        assertThat(readAll(get("/api/account/tokens", agent), "$[*].name")).containsExactly("Claude Code");
        assertThat(readAll(get("/api/account/tokens", agent), "$[*].scope")).containsExactly("MCP_TOOLS");
        assertThat(issued).bodyJson().isLenientlyEqualTo("""
                {"expires_in": 7776000}
                """);
        assertThat(mvc.get()
                        .uri("/api/requests/mine")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .exchange())
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R67-2-1")
    void theConsentAndTheTokenItBringsAreRecordedInTheAuditLog() {
        RequestPostProcessor admin = signedIn("oauth.audit." + UUID.randomUUID() + "@example.com", "管理者", "ADMIN");
        String client = register("Claude Code", REDIRECT);
        URI redirect = decide(authorizeQuery(client, REDIRECT), true);
        assertThat(token(client, codeOf(redirect), REDIRECT, verifier)).hasStatusOk();

        List<Map<String, Object>> entries = JsonPath.read(
                body(get("/api/audit-log?area=USERS", admin)),
                "$.entries[?(@.actor.id == '" + idOf(agentEmail) + "')]['action','changes']");
        assertThat(entries)
                .containsExactly(
                        Map.of(
                                "action",
                                "API_TOKEN_ISSUED",
                                "changes",
                                List.of(Map.of("field", "name", "before", "", "after", "Claude Code"))),
                        Map.of(
                                "action",
                                "APP_AUTHORIZED",
                                "changes",
                                List.of(Map.of("field", "app", "before", "", "after", "Claude Code"))));
    }

    @Test
    @Requirement(id = "R67-2-4", value = "1 つの IP アドレスから登録できる OAuth のクライアントは 1 時間に 10 件までで、超えると 429 を返す")
    void oneAddressRegistersTenClientsAnHour() {
        for (int i = 0; i < 10; i++) {
            register("Claude Code " + i, REDIRECT);
        }

        assertThat(mvc.post()
                        .uri("/api/oauth/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                Map.of("client_name", "11", "redirect_uris", List.of(REDIRECT))))
                        .exchange())
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(mvc.post()
                        .uri("/api/oauth/clients")
                        .with(request -> {
                            request.setRemoteAddr("198.51.100.30");
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                Map.of("client_name", "11", "redirect_uris", List.of(REDIRECT))))
                        .exchange())
                .hasStatus(HttpStatus.CREATED);

        time.advance(Duration.ofHours(1));

        register("Claude Code", REDIRECT);
    }

    @Test
    @Requirement(id = "R69-0-173", value = "認可のコードは、発行したアプリ・戻り先・検証の値がそろったときだけ 5 分以内に 1 回使え、秘密のあるアプリは秘密も要る")
    void aCodeWorksOnceForTheClientRedirectAndVerifierItWasIssuedFor() {
        String client = register("エディター", REDIRECT, "http://localhost:9000/cb");
        String other = register("ほかのアプリ", REDIRECT);

        String code = codeOf(decide(authorizeQuery(client, REDIRECT), true));
        assertThat(token(client, code, REDIRECT, verifier + "x")).bodyJson().isLenientlyEqualTo("""
                {"error": "invalid_grant"}
                """);
        assertThat(token(client, code, REDIRECT, verifier)).hasStatus(HttpStatus.BAD_REQUEST);

        String stolen = codeOf(decide(authorizeQuery(client, REDIRECT), true));
        assertThat(token(other, stolen, REDIRECT, verifier)).hasStatus(HttpStatus.BAD_REQUEST);
        String moved = codeOf(decide(authorizeQuery(client, REDIRECT), true));
        assertThat(token(client, moved, "http://localhost:9000/cb", verifier)).hasStatus(HttpStatus.BAD_REQUEST);

        String late = codeOf(decide(authorizeQuery(client, REDIRECT), true));
        time.advance(Duration.ofMinutes(5));
        assertThat(token(client, late, REDIRECT, verifier)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(get("/api/account/tokens", agent)).bodyJson().isLenientlyEqualTo("[]");
    }

    @Test
    @Requirement(id = "R69-0-173")
    void aConfidentialClientMustAlsoPresentItsSecret() {
        MvcTestResult registered = mvc.post()
                .uri("/api/oauth/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "client_name",
                        "Copilot Studio",
                        "redirect_uris",
                        List.of("https://global.consent.example.net/redirect"),
                        "token_endpoint_auth_method",
                        "client_secret_basic")))
                .exchange();
        assertThat(registered).hasStatus(HttpStatus.CREATED);
        assertThat(read(registered, "$.token_endpoint_auth_method")).isEqualTo("client_secret_basic");
        String client = read(registered, "$.client_id");
        String secret = read(registered, "$.client_secret");
        String redirect = "https://global.consent.example.net/redirect";

        String withoutSecret = codeOf(decide(authorizeQuery(client, redirect), true));
        assertThat(token(client, withoutSecret, redirect, verifier)).hasStatus(HttpStatus.BAD_REQUEST);
        String wrongSecret = codeOf(decide(authorizeQuery(client, redirect), true));
        assertThat(mvc.post()
                        .uri("/api/oauth/token")
                        .header(HttpHeaders.AUTHORIZATION, basic(client, secret + "x"))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .formField("grant_type", "authorization_code")
                        .formField("code", wrongSecret)
                        .formField("redirect_uri", redirect)
                        .formField("code_verifier", verifier))
                .hasStatus(HttpStatus.BAD_REQUEST);

        String inHeader = codeOf(decide(authorizeQuery(client, redirect), true));
        assertThat(mvc.post()
                        .uri("/api/oauth/token")
                        .header(HttpHeaders.AUTHORIZATION, basic(client, secret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .formField("grant_type", "authorization_code")
                        .formField("code", inHeader)
                        .formField("redirect_uri", redirect)
                        .formField("code_verifier", verifier))
                .hasStatusOk();
        String inBody = codeOf(decide(authorizeQuery(client, redirect), true));
        assertThat(mvc.post()
                        .uri("/api/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .formField("grant_type", "authorization_code")
                        .formField("code", inBody)
                        .formField("client_id", client)
                        .formField("client_secret", secret)
                        .formField("redirect_uri", redirect)
                        .formField("code_verifier", verifier))
                .hasStatusOk();
        assertThat(readAll(get("/api/account/tokens", agent), "$[*].name"))
                .containsExactly("Copilot Studio", "Copilot Studio");
    }

    @Test
    @Requirement(id = "R69-0-171")
    void refusingSendsTheAgentBackWithoutACode() {
        String client = register("Claude Code", REDIRECT);

        URI redirect = decide(authorizeQuery(client, REDIRECT), false);

        assertThat(redirect.toString()).isEqualTo(REDIRECT + "?error=access_denied&state=xyz");
    }

    @Test
    @Requirement(id = "R69-0-174", value = "アプリの登録は https・ループバック・アプリ固有のスキームの戻り先を 1〜5 個受け付け、認可は登録した戻り先と S256 の検証だけを認める")
    void onlyRegisteredRedirectsAndTheS256MethodAreAccepted() {
        assertThat(mvc.post()
                        .uri("/api/oauth/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                Map.of("client_name", "罠", "redirect_uris", List.of("http://evil.example/cb")))))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"error": "invalid_client_metadata"}
                        """);
        assertThat(mvc.post()
                        .uri("/api/oauth/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"client_name\": 1, \"redirect_uris\": \"x\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"error": "invalid_client_metadata"}
                        """);
        assertThat(mvc.post()
                        .uri("/api/oauth/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"error": "invalid_client_metadata"}
                        """);
        String client = register("Claude Code", REDIRECT);

        assertThat(mvc.post()
                        .uri("/api/oauth/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "redirect_uris", List.of(REDIRECT), "token_endpoint_auth_method", "private_key_jwt"))))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/oauth/authorizations?" + authorizeQuery(client, "https://evil.example/cb"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(
                        "/api/oauth/authorizations?"
                                + authorizeQuery(client, REDIRECT).replace("S256", "plain"),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/oauth/authorizations?" + authorizeQuery("unknown", REDIRECT), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-171")
    void onlyASignedInUserCanApprove() {
        String authorize = authorizeQuery(register("Claude Code", REDIRECT), REDIRECT);

        assertThat(get("/api/oauth/authorizations?" + authorize, anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(post("/api/oauth/authorizations?" + authorize, Map.of("approved", true), anonymous()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-175")
    void aDeactivatedUserGetsNoToken() {
        String client = register("Claude Code", REDIRECT);
        String code = codeOf(decide(authorizeQuery(client, REDIRECT), true));
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", agentEmail)
                .update();

        assertThat(token(client, code, REDIRECT, verifier)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-175", value = "アプリの接続でも API トークンは 1 人 10 個までで、空きが無いと許可もトークンの発行もせず、止めたアカウントには発行しない")
    void anAgentGetsATokenOnlyWhileTheUserHasRoomForOne() {
        String client = register("Claude Code", REDIRECT);
        for (int i = 1; i < 10; i++) {
            assertThat(post("/api/account/tokens", Map.of("name", "CI " + i), agent))
                    .hasStatus(HttpStatus.CREATED);
        }
        String authorize = authorizeQuery(client, REDIRECT);
        String last = codeOf(decide(authorize, true));
        String spare = codeOf(decide(authorize, true));

        assertThat(token(client, last, REDIRECT, verifier)).hasStatusOk();
        assertThat(token(client, spare, REDIRECT, verifier)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/oauth/authorizations?" + authorize, Map.of("approved", true), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get("/api/account/tokens", agent), "$[*].name")).hasSize(10);
    }

    @Test
    @Requirement(id = "R69-0-175")
    void expiredTokensMakeRoomForAnAgent() {
        String client = register("Claude Code", REDIRECT);
        for (int i = 1; i <= 10; i++) {
            assertThat(post("/api/account/tokens", Map.of("name", "CI " + i), agent))
                    .hasStatus(HttpStatus.CREATED);
        }
        expireTokens();
        String authorize = authorizeQuery(client, REDIRECT);
        String code = codeOf(decide(authorize, true));
        for (int i = 1; i <= 10; i++) {
            assertThat(post("/api/account/tokens", Map.of("name", "CD " + i), agent))
                    .hasStatus(HttpStatus.CREATED);
        }
        expireTokens();

        assertThat(token(client, code, REDIRECT, verifier)).hasStatusOk();
        assertThat(readAll(get("/api/account/tokens", agent), "$[*].name")).containsExactly("Claude Code");
    }

    @Test
    void theTokenEndpointAnswersOnlyTheAuthorizationCodeGrant() {
        assertThat(mvc.post()
                        .uri("/api/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("grant_type=client_credentials"))
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"error": "unsupported_grant_type"}
                        """);
        assertThat(mvc.post()
                        .uri("/api/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("grant_type=authorization_code&code=abc"))
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"error": "invalid_request"}
                        """);
    }

    private void expireTokens() {
        jdbc.sql("""
                        UPDATE api_tokens SET expires_at = now() - interval '1 day'
                        WHERE user_id = (SELECT id FROM users WHERE email = :email)
                        """).param("email", agentEmail).update();
    }

    private String register(String name, String... redirects) {
        MvcTestResult registered = mvc.post()
                .uri("/api/oauth/clients")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("client_name", name, "redirect_uris", List.of(redirects))))
                .exchange();
        assertThat(registered).hasStatus(HttpStatus.CREATED);
        assertThat(read(registered, "$.token_endpoint_auth_method")).isEqualTo("none");
        return read(registered, "$.client_id");
    }

    private String authorizeQuery(String client, String redirect) {
        return UriComponentsBuilder.newInstance()
                .queryParam("response_type", "code")
                .queryParam("client_id", client)
                .queryParam("redirect_uri", redirect)
                .queryParam("code_challenge", challengeOf(verifier))
                .queryParam("code_challenge_method", "S256")
                .queryParam("state", "xyz")
                .queryParam("resource", "http://localhost:8080/api/mcp")
                .encode()
                .build()
                .toUriString()
                .substring(1);
    }

    private URI decide(String authorize, boolean approved) {
        MvcTestResult decided = post("/api/oauth/authorizations?" + authorize, Map.of("approved", approved), agent);
        assertThat(decided).hasStatusOk();
        return URI.create(read(decided, "$.redirectUri"));
    }

    private MvcTestResult token(String client, String code, String redirect, String presentedVerifier) {
        return mvc.post()
                .uri("/api/oauth/token")
                .with(csrf().useInvalidToken())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .formField("grant_type", "authorization_code")
                .formField("code", code)
                .formField("client_id", client)
                .formField("redirect_uri", redirect)
                .formField("code_verifier", presentedVerifier)
                .exchange();
    }

    private static String basic(String client, String secret) {
        return "Basic " + Base64.getEncoder().encodeToString((client + ":" + secret).getBytes(StandardCharsets.UTF_8));
    }

    private static String codeOf(URI redirect) {
        return Objects.requireNonNull(
                UriComponentsBuilder.fromUri(redirect).build().getQueryParams().getFirst("code"));
    }

    private static String challengeOf(String verifier) {
        try {
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(
                            MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
