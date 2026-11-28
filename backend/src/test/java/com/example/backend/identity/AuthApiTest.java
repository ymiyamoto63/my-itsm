package com.example.backend.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.TestcontainersConfiguration;
import jakarta.servlet.http.HttpSession;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

    private static final String EMAIL = "agent.test@example.com";
    private static final String PASSWORD = "correct horse battery staple";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcClient jdbc;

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
    void wrongPasswordIsRejected() {
        assertThat(postSignIn(EMAIL, "wrong")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unknownEmailIsRejected() {
        assertThat(postSignIn("nobody@example.com", PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void signInWithoutCsrfTokenIsForbidden() {
        assertThat(mvc.post()
                        .uri("/api/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("email", EMAIL)
                        .param("password", PASSWORD))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void signOutEndsTheSession() {
        MockHttpSession session = (MockHttpSession) signIn(EMAIL, PASSWORD);

        assertThat(mvc.post().uri("/api/auth/logout").session(session).with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/auth/me").session(session)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/requests/mine").session(session)).hasStatus(HttpStatus.UNAUTHORIZED);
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
