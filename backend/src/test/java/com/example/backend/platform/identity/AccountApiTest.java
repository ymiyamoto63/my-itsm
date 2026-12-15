package com.example.backend.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.platform.identity.application.SignedInUser;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AccountApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final String PASSWORD = "first password";
    private static final String NEW_PASSWORD = "second password";

    private String email = "";
    private RequestPostProcessor self;

    @BeforeEach
    void setUp() {
        email = "account" + RUNS.incrementAndGet() + "." + System.nanoTime() + "@example.com";
        jdbc.sql("""
                        INSERT INTO users (email, display_name, password_hash, role)
                        VALUES (:email, 'アカウント 七郎', :hash, 'CUSTOMER')
                        """)
                .param("email", email)
                .param(
                        "hash",
                        Objects.requireNonNull(PasswordEncoderFactories.createDelegatingPasswordEncoder()
                                .encode(PASSWORD)))
                .update();
        self = signedIn(email, "unused", "CUSTOMER");
    }

    @Test
    @Requirement(id = "R69-0-156", value = "利用者は自分の表示名を 1〜100 文字で変えられる")
    void usersRenameThemselves() {
        assertThat(put("/api/account", Map.of("displayName", " 新しい 七郎 "), self))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"email": "%s", "displayName": "新しい 七郎", "role": "CUSTOMER"}
                        """.formatted(email));
        assertThat(get("/api/auth/me", self))
                .bodyJson()
                .extractingPath("$.displayName")
                .isEqualTo("新しい 七郎");
        assertThat(put("/api/account", Map.of("displayName", " "), self)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/account", Map.of("displayName", "あ".repeat(101)), self))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/account", Map.of("displayName", "誰か"), anonymous()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-158", value = "パスワードの変更には今のパスワードが要り、変えるとほかのセッションはログアウトし、変えたセッションは残る")
    void usersChangeTheirPasswordWithTheCurrentOne() {
        assertThat(changePassword("wrong password", NEW_PASSWORD)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(changePassword(PASSWORD, "short")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(postSignIn(PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(changePassword(PASSWORD, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(postSignIn(PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(postSignIn(NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put("/api/account/password", Map.of("currentPassword", "x", "password", NEW_PASSWORD), anonymous()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R67-2-1")
    void aPasswordChangeIsRecordedInTheAuditLog() {
        RequestPostProcessor admin = signedIn("account.audit." + UUID.randomUUID() + "@example.com", "管理者", "ADMIN");
        assertThat(put(
                        "/api/account/password",
                        Map.of("currentPassword", PASSWORD, "password", NEW_PASSWORD, "revokeApiTokens", true),
                        self))
                .hasStatus(HttpStatus.NO_CONTENT);

        List<Map<String, Object>> entries = JsonPath.read(
                body(get("/api/audit-log?area=USERS", admin)),
                "$.entries[?(@.actor.id == '" + idOf(email) + "')]['action','subject','changes']");
        assertThat(entries)
                .containsExactly(Map.of(
                        "action",
                        "PASSWORD_CHANGED",
                        "subject",
                        "アカウント 七郎 <" + email + ">",
                        "changes",
                        List.of(Map.of("field", "apiTokensRevoked", "before", "", "after", "true"))));
    }

    @Test
    @Requirement(id = "R69-0-158")
    void aNewPasswordSignsOutTheOtherSessionsButKeepsThisOne() {
        MockHttpSession here = sessionOf(postSignIn(PASSWORD));
        MockHttpSession elsewhere = sessionOf(postSignIn(PASSWORD));
        assertThat(myRequests(elsewhere)).hasStatusOk();

        assertThat(mvc.put()
                        .uri("/api/account/password")
                        .session(here)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("currentPassword", PASSWORD, "password", NEW_PASSWORD)))
                        .with(csrf())
                        .exchange())
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(myRequests(here)).hasStatusOk();
        assertThat(myRequests(elsewhere)).hasStatus(HttpStatus.UNAUTHORIZED);
        SecurityContext kept = (SecurityContext) Objects.requireNonNull(
                here.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertThat(Objects.requireNonNull(kept.getAuthentication()).getPrincipal())
                .isInstanceOfSatisfying(
                        SignedInUser.class,
                        user -> assertThat(user.getPassword()).isNull());
    }

    @Test
    @Requirement(id = "R69-0-160")
    void aResetPasswordSignsOutEverySession() {
        MockHttpSession session = sessionOf(postSignIn(PASSWORD));
        assertThat(myRequests(session)).hasStatusOk();
        requestReset(email);
        String text = mailpit.receivedBy(email).getFirst().text();
        String token = text.substring(text.indexOf("/account-setup/") + "/account-setup/".length())
                .strip();

        assertThat(post("/api/account-setup/" + token, Map.of("password", NEW_PASSWORD), anonymous()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(myRequests(session)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-160")
    void aResetPasswordRevokesEveryApiToken() {
        String secret = read(post("/api/account/tokens", Map.of("name", "CI"), self), "$.secret");
        assertThat(withToken(secret)).hasStatusOk();
        requestReset(email);
        String text = mailpit.receivedBy(email).getFirst().text();
        String token = text.substring(text.indexOf("/account-setup/") + "/account-setup/".length())
                .strip();

        assertThat(post("/api/account-setup/" + token, Map.of("password", NEW_PASSWORD), anonymous()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(withToken(secret)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-159")
    void aPasswordChangeKeepsTheApiTokensUnlessAsked() {
        String kept = read(post("/api/account/tokens", Map.of("name", "残す"), self), "$.secret");

        assertThat(changePassword(PASSWORD, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(withToken(kept)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-159", value = "パスワードを変えるときは、頼んだときだけ自分の API トークンをすべて取り消す")
    void aPasswordChangeRevokesTheApiTokensWhenAsked() {
        String revoked = read(post("/api/account/tokens", Map.of("name", "消す"), self), "$.secret");

        assertThat(put(
                        "/api/account/password",
                        Map.of("currentPassword", PASSWORD, "password", NEW_PASSWORD, "revokeApiTokens", true),
                        self))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(withToken(revoked)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(jdbc.sql("SELECT count(*) FROM api_tokens WHERE user_id = :id")
                        .param("id", UUID.fromString(idOf(email)))
                        .query(Long.class)
                        .single())
                .isZero();
    }

    @Test
    @Requirement(id = "R69-0-160", value = "パスワードを忘れた人はメールで届く 2 時間有効なリンクから決め直せ、決め直すとすべてのセッションと API トークンが使えなくなる")
    void aForgottenPasswordIsResetFromAMailedLinkThatLastsTwoHours() {
        assertThat(requestReset(" " + email.toUpperCase(java.util.Locale.ROOT) + " "))
                .hasStatus(HttpStatus.NO_CONTENT);

        List<ReceivedMail> mails = mailpit.receivedBy(email);
        assertThat(mails).extracting(ReceivedMail::subject).containsExactly("パスワードの再設定");
        String text = mails.getFirst().text();
        assertThat(text).contains("アカウント 七郎 さん", "2 時間", "心当たりがないときは");
        String token = text.substring(text.indexOf("/account-setup/") + "/account-setup/".length())
                .strip();
        assertThat(minutesLeft()).isBetween(119L, 120L);

        assertThat(post("/api/account-setup/" + token, Map.of("password", NEW_PASSWORD), anonymous()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(postSignIn(NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(postSignIn(PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-161", value = "パスワードの再設定の受付は、アドレスがあるかどうかを答えで分からせず、無いアドレスと止めたアカウントにはメールを送らない")
    void resetsSayNothingAboutWhichAddressesExist() {
        String unknown = "nobody." + email;
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", email)
                .update();

        assertThat(requestReset(unknown)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(requestReset(email)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(requestReset("not an address")).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(mailpit.receivedBy(unknown)).isEmpty();
        assertThat(mailpit.receivedBy(email)).isEmpty();
        assertThat(jdbc.sql("SELECT count(*) FROM password_setup_tokens WHERE user_id = :id")
                        .param("id", UUID.fromString(idOf(email)))
                        .query(Long.class)
                        .single())
                .isZero();
    }

    @Test
    @Requirement(id = "R69-0-152")
    void invitationsLastSevenDays() {
        RequestPostProcessor admin = signedIn("account.admin@example.com", "管理者", "ADMIN");
        String invited = "seven." + email;
        assertThat(post("/api/users", Map.of("email", invited, "displayName", "招待", "role", "AGENT"), admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(jdbc.sql("""
                        SELECT round(extract(epoch FROM expires_at - now()) / 3600)
                        FROM password_setup_tokens WHERE user_id = :id
                        """)
                        .param("id", UUID.fromString(idOf(invited)))
                        .query(Long.class)
                        .single())
                .isEqualTo(7 * 24L);
    }

    private long minutesLeft() {
        return jdbc.sql("""
                        SELECT floor(extract(epoch FROM expires_at - now()) / 60)
                        FROM password_setup_tokens WHERE user_id = :id
                        """)
                .param("id", UUID.fromString(idOf(email)))
                .query(Long.class)
                .single();
    }

    private MvcTestResult withToken(String secret) {
        return mvc.get()
                .uri("/api/requests/mine")
                .header(org.springframework.http.HttpHeaders.AUTHORIZATION, "Bearer " + secret)
                .exchange();
    }

    private MvcTestResult changePassword(String current, String password) {
        return put("/api/account/password", Map.of("currentPassword", current, "password", password), self);
    }

    private MvcTestResult requestReset(String address) {
        return post("/api/password-reset", Map.of("email", address), anonymous());
    }

    private MvcTestResult myRequests(MockHttpSession session) {
        return mvc.get().uri("/api/requests/mine").session(session).exchange();
    }

    private static MockHttpSession sessionOf(MvcTestResult signIn) {
        assertThat(signIn).hasStatus(HttpStatus.NO_CONTENT);
        return (MockHttpSession) Objects.requireNonNull(signIn.getRequest().getSession(false));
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
