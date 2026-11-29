package com.example.backend.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class SignUpApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final String PASSWORD = "my own password";

    private RequestPostProcessor admin;
    private String email = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("signup.admin@example.com", "管理者", "ADMIN");
        email = "signup" + RUNS.incrementAndGet() + "." + System.nanoTime() + "@example.com";
    }

    @AfterEach
    void closeSignUp() {
        put("/api/settings/sign-up", Map.of("open", false), admin);
    }

    @Test
    void signUpIsClosedUntilAnAdminOpensIt() {
        RequestPostProcessor agent = signedIn("signup.agent@example.com", "担当者", "AGENT");

        assertThat(get("/api/sign-up", anonymous()))
                .bodyJson()
                .extractingPath("$.open")
                .isEqualTo(false);
        assertThat(signUp(email, "八郎")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/settings/sign-up", Map.of("open", true), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/settings/sign-up", Map.of("open", true), anonymous()))
                .hasStatus(HttpStatus.UNAUTHORIZED);

        assertThat(put("/api/settings/sign-up", Map.of("open", true), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.open")
                .isEqualTo(true);
        assertThat(get("/api/sign-up", anonymous()))
                .bodyJson()
                .extractingPath("$.open")
                .isEqualTo(true);
        assertThat(mailpit.receivedBy(email)).isEmpty();
    }

    @Test
    void aNewCustomerConfirmsTheAddressByChoosingAPassword() {
        open();

        assertThat(signUp(" " + email.toUpperCase(java.util.Locale.ROOT) + " ", " 登録 八郎 "))
                .hasStatus(HttpStatus.NO_CONTENT);

        List<ReceivedMail> mails = mailpit.receivedBy(email);
        assertThat(mails).extracting(ReceivedMail::subject).containsExactly("アカウントの登録");
        String text = mails.getFirst().text();
        assertThat(text).contains("登録 八郎 さん", "24 時間");
        assertThat(get("/api/users?q=" + email, admin)).bodyJson().isLenientlyEqualTo("""
                        [{"displayName": "登録 八郎", "role": "CUSTOMER", "status": "INVITED"}]
                        """);
        assertThat(postSignIn(PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);

        assertThat(post("/api/account-setup/" + tokenIn(text), Map.of("password", PASSWORD), anonymous()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(postSignIn(PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void signingUpWithAKnownAddressSendsAResetLinkInstead() {
        open();
        signUp(email, "最初");

        assertThat(signUp(email, "二度目")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mailpit.receivedBy(email))
                .extracting(ReceivedMail::subject)
                .containsExactly("アカウントの登録", "パスワードの再設定");
        assertThat(readAll(get("/api/users?q=" + email, admin), "$[*].displayName"))
                .containsExactly("最初");

        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", email)
                .update();
        assertThat(signUp(email, "三度目")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mailpit.receivedBy(email)).hasSize(2);
    }

    @Test
    void signUpsNeedAnAddressAndAName() {
        open();

        assertThat(signUp("not an address", "名前")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(signUp(email, " ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(signUp(email, "あ".repeat(101))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mailpit.receivedBy(email)).isEmpty();
    }

    private void open() {
        assertThat(put("/api/settings/sign-up", Map.of("open", true), admin)).hasStatusOk();
    }

    private MvcTestResult signUp(String address, String displayName) {
        return post("/api/sign-up", Map.of("email", address, "displayName", displayName), anonymous());
    }

    private static String tokenIn(String text) {
        return text.substring(text.indexOf("/account-setup/") + "/account-setup/".length())
                .strip();
    }

    private static RequestPostProcessor anonymous() {
        return request -> request;
    }

    private MvcTestResult postSignIn(String password) {
        return mvc.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", password)
                .with(csrf())
                .exchange();
    }
}
