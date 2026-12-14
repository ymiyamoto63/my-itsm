package com.example.backend.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import jakarta.servlet.http.HttpSession;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class AuthApiTest extends ApiTest {

    private static final String EMAIL = "agent.test@example.com";
    private static final String PASSWORD = "correct horse battery staple";

    @BeforeEach
    void createUser() {
        jdbc.sql("""
                        INSERT INTO users (email, display_name, password_hash, role)
                        VALUES (:email, 'テスト エージェント', :hash, 'AGENT')
                        ON CONFLICT (email) DO NOTHING
                        """)
                .param("email", EMAIL)
                .param(
                        "hash",
                        Objects.requireNonNull(PasswordEncoderFactories.createDelegatingPasswordEncoder()
                                .encode(PASSWORD)))
                .update();
    }

    @Test
    void signedOutVisitorHasNoCurrentUser() {
        assertThat(mvc.get().uri("/api/auth/me")).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R69-0-165", value = "メールアドレスとパスワードでログインし、間違ったパスワードと無いアドレスは同じく拒み、ログアウトするとセッションが終わる")
    void signInThenReadCurrentUser() {
        HttpSession session = signIn("  Agent.Test@Example.com ", PASSWORD);

        assertThat(mvc.get().uri("/api/auth/me").session((MockHttpSession) session))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"email": "agent.test@example.com", "displayName": "テスト エージェント", "role": "AGENT"}
                        """);
    }

    @Test
    @Requirement(id = "R69-0-165")
    void wrongPasswordIsRejected() {
        assertThat(postSignIn(EMAIL, "wrong")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-165")
    void unknownEmailIsRejected() {
        assertThat(postSignIn("nobody@example.com", PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-166")
    void signInWithoutCsrfTokenIsForbidden() {
        assertThat(mvc.post()
                        .uri("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("email", EMAIL)
                        .param("password", PASSWORD))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-165")
    void signOutEndsTheSession() {
        MockHttpSession session = (MockHttpSession) signIn(EMAIL, PASSWORD);

        assertThat(mvc.post().uri("/api/auth/logout").session(session).with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/auth/me").session(session)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/requests/mine").session(session)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-166", value = "画面のセッションでログインやデータの変更をするには CSRF のトークンが要り、セッションでは MCP サーバーを使えない")
    void aSessionChangesDataOnlyWithACsrfTokenAndNeverReachesTheTokenOnlyPaths() {
        MockHttpSession session = (MockHttpSession) signIn(EMAIL, PASSWORD);

        assertThat(mvc.post().uri("/api/auth/logout").session(session)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post()
                        .uri("/api/mcp")
                        .session(session)
                        .header("Accept", "application/json, text/event-stream")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/list\"}"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/auth/me").session(session)).hasStatusOk();
    }

    @Test
    void unknownPathsAreDenied() {
        assertThat(mvc.get().uri("/internal")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult postSignIn(String email, String password) {
        return mvc.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", password)
                .with(csrf())
                .exchange();
    }

    private HttpSession signIn(String email, String password) {
        MvcTestResult result = postSignIn(email, password);
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        return Objects.requireNonNull(result.getRequest().getSession(false));
    }
}
