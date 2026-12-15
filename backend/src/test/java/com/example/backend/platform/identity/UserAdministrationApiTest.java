package com.example.backend.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.SetupPurpose;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class UserAdministrationApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final String PASSWORD = "correct horse battery";

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String adminId = "";
    private String email = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("users.admin@example.com", "ユーザー管理者", "ADMIN");
        agent = signedIn("users.agent@example.com", "ユーザー担当者", "AGENT");
        customer = signedIn("users.customer@example.com", "ユーザー顧客", "CUSTOMER");
        adminId = idOf("users.admin@example.com");
        email = "invited" + RUNS.incrementAndGet() + "." + System.nanoTime() + "@example.com";
    }

    @Test
    @Requirement(
            id = "R69-0-151",
            value = "管理者は、使われていないメールアドレスと 100 文字までの名前とロールを決めて招待し、招待された人はメールのリンクでパスワードを決めてからログインできる")
    void anInvitedUserSetsAPasswordFromTheMailedLinkAndSignsIn() {
        MvcTestResult invited = invite(" " + email.toUpperCase(java.util.Locale.ROOT) + " ", " 新人 三郎 ", "AGENT");
        assertThat(invited).hasStatus(HttpStatus.CREATED).bodyJson().isLenientlyEqualTo("""
                        {"user": {"email": "%s", "displayName": "新人 三郎", "role": "AGENT", "status": "INVITED"}}
                        """.formatted(email));
        String link = read(invited, "$.link");
        assertThat(link).startsWith(SITE_URL + "account-setup/");

        List<ReceivedMail> mails = mailpit.receivedBy(email);
        assertThat(mails).extracting(ReceivedMail::subject).containsExactly("サービスデスクへの招待");
        assertThat(mails.getFirst().text()).contains("新人 三郎 さん", "ユーザー管理者 さんが、あなたをサービスデスクに招待しました", "7 日間", link);

        String token = tokenOf(link);
        assertThat(get("/api/account-setup/" + token, anonymous()))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"email": "%s", "displayName": "新人 三郎"}
                        """.formatted(email));
        assertThat(postSignIn(email, PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);

        assertThat(setPassword(token, "short")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(setPassword(token, "あ".repeat(25))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(setPassword(token, PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(postSignIn(email, PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/account-setup/" + token, anonymous())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(setPassword(token, "another password")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(statusOf(email)).isEqualTo("ACTIVE");
    }

    @Test
    @Requirement(id = "R69-0-151")
    void invitationsNeedANewEmailAddressAndAName() {
        assertThat(invite("users.agent@example.com", "重複", "AGENT")).hasStatus(HttpStatus.CONFLICT);
        assertThat(invite("not an address", "名前", "AGENT")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(invite(email, "  ", "AGENT")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(invite(email, "あ".repeat(101), "AGENT")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/users", Map.of("email", email, "displayName", "名前", "role", "OWNER"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mailpit.receivedBy(email)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-153", value = "ユーザーの一覧・招待・変更ができるのは管理者だけで、名前とメールアドレスで探し、ロールで絞れる")
    void onlyAdminsManageUsers() {
        String agentId = idOf("users.agent@example.com");

        assertThat(get("/api/users", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/users", customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/users", anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(post("/api/users", Map.of("email", email, "displayName", "名前", "role", "ADMIN"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/users/" + agentId, update("ユーザー担当者", "ADMIN", true), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/users/" + agentId + "/invitation", Map.of(), customer))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-152", value = "招待のリンクは 7 日間有効で、招待し直すと前のリンクは使えず、パスワードを決めた後と止めたアカウントでは使えない")
    void aNewInvitationReplacesTheOldLinkUntilThePasswordIsSet() {
        MvcTestResult invited = invite(email, "再送 四郎", "CUSTOMER");
        String id = read(invited, "$.user.id");
        String first = tokenOf(read(invited, "$.link"));

        MvcTestResult resent = post("/api/users/" + id + "/invitation", Map.of(), admin);
        assertThat(resent)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.user.status")
                .isEqualTo("INVITED");
        String second = tokenOf(read(resent, "$.link"));
        assertThat(mailpit.receivedBy(email)).hasSize(2);

        assertThat(get("/api/account-setup/" + first, anonymous())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(setPassword(second, PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(post("/api/users/" + id + "/invitation", Map.of(), admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/users/" + java.util.UUID.randomUUID() + "/invitation", Map.of(), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-152")
    void expiredLinksAndLinksOfDeactivatedUsersDoNotWork() {
        String expired = tokenOf(read(invite(email, "期限 五郎", "CUSTOMER"), "$.link"));
        time.advance(SetupPurpose.INVITATION.validity().minusSeconds(1));
        assertThat(get("/api/account-setup/" + expired, anonymous())).hasStatusOk();
        time.advance(Duration.ofSeconds(1));
        assertThat(get("/api/account-setup/" + expired, anonymous())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(setPassword(expired, PASSWORD)).hasStatus(HttpStatus.NOT_FOUND);

        MvcTestResult resent = post("/api/users/" + idOf(email) + "/invitation", Map.of(), admin);
        String token = tokenOf(read(resent, "$.link"));
        assertThat(put("/api/users/" + idOf(email), update("期限 五郎", "CUSTOMER", false), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("DEACTIVATED");
        assertThat(get("/api/account-setup/" + token, anonymous())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(setPassword(token, PASSWORD)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-154", value = "ロールの変更はログイン中の人にもすぐ効き、止めたアカウントはセッションが切れてログインできず、戻すとまたログインできる")
    void deactivationEndsSessionsAndRoleChangesApplyAtOnce() {
        String id = activeUser("AGENT");
        MockHttpSession session = signIn(email, PASSWORD);
        assertThat(mvc.get().uri("/api/queue").session(session)).hasStatusOk();
        assertThat(staffEmails()).contains(email);

        assertThat(put("/api/users/" + id, update("降格 六郎", "CUSTOMER", true), admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"displayName": "降格 六郎", "role": "CUSTOMER", "status": "ACTIVE"}
                        """);
        assertThat(mvc.get().uri("/api/queue").session(session)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/auth/me").session(session))
                .bodyJson()
                .extractingPath("$.role")
                .isEqualTo("CUSTOMER");

        put("/api/users/" + id, update("降格 六郎", "AGENT", false), admin);
        assertThat(mvc.get().uri("/api/auth/me").session(session)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(postSignIn(email, PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(staffEmails()).doesNotContain(email);

        assertThat(put("/api/users/" + id, update("降格 六郎", "AGENT", true), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("ACTIVE");
        assertThat(postSignIn(email, PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(staffEmails()).contains(email);
    }

    @Test
    @Requirement(id = "R69-0-155", value = "管理者は自分のロールを変えることも、自分のアカウントを止めることもできない")
    void adminsCannotChangeTheirOwnRoleOrDeactivateThemselves() {
        assertThat(put("/api/users/" + adminId, update("ユーザー管理者", "AGENT", true), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/users/" + adminId, update("ユーザー管理者", "ADMIN", false), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/users/" + adminId, update(" 名前を変えた管理者 ", "ADMIN", true), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.displayName")
                .isEqualTo("名前を変えた管理者");
        put("/api/users/" + adminId, update("ユーザー管理者", "ADMIN", true), admin);
        assertThat(put("/api/users/" + java.util.UUID.randomUUID(), update("誰か", "AGENT", true), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/users/" + adminId, update(" ", "ADMIN", true), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-153")
    void searchMatchesNamesAndAddressesAndFiltersByRole() {
        String marker = "検索" + RUNS.incrementAndGet() + "X";
        invite(email, "山田 " + marker, "AGENT");
        String other = "other." + email;
        invite(other, "佐藤", "CUSTOMER");

        assertThat(emails(get("/api/users?q=" + marker.toLowerCase(java.util.Locale.ROOT), admin)))
                .containsExactly(email);
        assertThat(emails(get("/api/users?q=OTHER." + email, admin))).containsExactly(other);
        assertThat(emails(get("/api/users?q=" + email + "&role=CUSTOMER", admin)))
                .containsExactly(other);
        assertThat(emails(get("/api/users?role=ADMIN", admin)))
                .contains("users.admin@example.com")
                .doesNotContain("users.agent@example.com");
    }

    private MvcTestResult invite(String address, String displayName, String role) {
        return post("/api/users", Map.of("email", address, "displayName", displayName, "role", role), admin);
    }

    private static Map<String, Object> update(String displayName, String role, boolean active) {
        return Map.of("displayName", displayName, "role", role, "active", active);
    }

    private String activeUser(String role) {
        MvcTestResult invited = invite(email, "降格 六郎", role);
        assertThat(setPassword(tokenOf(read(invited, "$.link")), PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        return read(invited, "$.user.id");
    }

    private static String tokenOf(String link) {
        return link.substring(link.lastIndexOf('/') + 1);
    }

    private MvcTestResult setPassword(String token, String password) {
        return post("/api/account-setup/" + token, Map.of("password", password), anonymous());
    }

    private String statusOf(String address) {
        return read(get("/api/users?q=" + address, admin), "$[0].status");
    }

    private List<String> staffEmails() {
        return readAll(get("/api/staff", agent), "$[*].email");
    }

    private static List<String> emails(MvcTestResult result) {
        return readAll(result, "$[*].email");
    }

    private MvcTestResult postSignIn(String address, String password) {
        return mvc.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", address)
                .param("password", password)
                .with(csrf())
                .exchange();
    }

    private MockHttpSession signIn(String address, String password) {
        MvcTestResult result = postSignIn(address, password);
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        return (MockHttpSession) Objects.requireNonNull(result.getRequest().getSession(false));
    }
}
