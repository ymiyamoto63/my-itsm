package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.domain.TenantId;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class TenantBoundaryApiTest extends ApiTest {

    private static final String OTHER = "boundary";
    private static final AtomicInteger RUNS = new AtomicInteger();

    @Autowired
    private PasswordEncoder passwords;

    private TenantId other;
    private String email;

    @BeforeEach
    void setUp() {
        other = createTenant(OTHER);
        email = "boundary" + RUNS.incrementAndGet() + "." + System.nanoTime() + "@example.com";
    }

    @Test
    void aNewInstallationStartsWithoutAnyTenantOfItsOwn() {
        assertThat(jdbc.sql("SELECT count(*) FROM tenants WHERE slug = 'default'")
                        .query(Long.class)
                        .single())
                .isZero();
    }

    @Test
    void theSameAddressIsASeparateAccountInEachTenant() {
        addUser(HOME_TENANT, "home-password");
        addUser(other, "other-password");

        assertThat(signIn(HOME_TENANT_SLUG, "other-password")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(signIn(OTHER, "home-password")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(signIn(HOME_TENANT_SLUG, "home-password")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(signIn(OTHER, "other-password")).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void aSessionOfOneTenantIsSignedOutAtAnother() {
        addUser(HOME_TENANT, "home-password");
        MockHttpSession session = (MockHttpSession)
                signIn(HOME_TENANT_SLUG, "home-password").getRequest().getSession();

        assertThat(mvc.get().uri("/api/requests/mine").session(session)).hasStatusOk();
        assertThat(mvc.get().uri("/api/requests/mine").session(session).with(inTenant(OTHER)))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/auth/me").session(session).with(inTenant(OTHER)))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void aSessionOutsideAnyTenantIsSignedOut() {
        addUser(HOME_TENANT, "home-password");
        MockHttpSession session = (MockHttpSession)
                signIn(HOME_TENANT_SLUG, "home-password").getRequest().getSession();

        assertThat(mvc.get().uri("/actuator/health").session(session).with(host("localhost")))
                .hasStatusOk();
    }

    @Test
    void aSignedInUserOfOneTenantIsUnknownAtAnother() {
        RequestPostProcessor agent = signedIn(email, "担当者", "AGENT");

        assertThat(get("/api/requests/mine", agent)).hasStatusOk();
        assertThat(get("/api/requests/mine", both(agent, inTenant(OTHER)))).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void anApiTokenOfOneTenantIsUnknownAtAnother() {
        RequestPostProcessor agent = signedIn(email, "担当者", "AGENT");
        String secret = read(post("/api/account/tokens", Map.of("name", "監視"), agent), "$.secret");

        assertThat(withToken(secret, inTenant(HOME_TENANT_SLUG))).hasStatusOk();
        assertThat(withToken(secret, inTenant(OTHER))).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get()
                        .uri("/api/context")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secret)
                        .with(host("localhost"))
                        .exchange())
                .hasStatusOk();
    }

    @Test
    void aSetupLinkWorksOnlyInItsTenant() {
        RequestPostProcessor admin = signedInAt(other, OTHER, "boundary.admin@example.com", "管理者", "ADMIN");
        String link =
                read(post("/api/users", Map.of("email", email, "displayName", "新人", "role", "AGENT"), admin), "$.link");
        assertThat(link).startsWith("http://" + OTHER + "." + TENANT_DOMAIN + ":8080/account-setup/");
        String token = URI.create(link).getPath().substring("/account-setup/".length());

        assertThat(get("/api/account-setup/" + token, anonymous())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/account-setup/" + token, inTenant(OTHER))).hasStatusOk();
    }

    @Test
    void aNewTenantStartsWithClosedSignUpAndKeepsItsOwnSetting() {
        TenantId fresh = createTenant("fresh" + RUNS.incrementAndGet());
        String slug = "fresh" + RUNS.get();
        RequestPostProcessor admin = signedInAt(fresh, slug, "fresh.admin@example.com", "管理者", "ADMIN");

        assertThat(get("/api/sign-up", inTenant(slug)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.open")
                .isEqualTo(false);
        assertThat(put("/api/settings/sign-up", Map.of("open", true), admin)).hasStatusOk();

        assertThat(get("/api/sign-up", inTenant(slug)))
                .bodyJson()
                .extractingPath("$.open")
                .isEqualTo(true);
        assertThat(get("/api/sign-up", inTenant(OTHER)))
                .bodyJson()
                .extractingPath("$.open")
                .isEqualTo(false);
    }

    @Test
    void anUnknownTenantAndAHostWithoutATenantFindNothing() {
        assertThat(get("/api/auth/me", inTenant("nosuch"))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/auth/me", host("localhost"))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/auth/me", host("deep.home." + TENANT_DOMAIN))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/auth/me", host("Home." + TENANT_DOMAIN))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/actuator/health", host("localhost")))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("UP");
    }

    private void addUser(TenantId tenant, String password) {
        try (var _ = CurrentTenant.enter(tenant)) {
            jdbc.sql("""
                            INSERT INTO users (email, display_name, password_hash, role)
                            VALUES (:email, '利用者', :hash, 'AGENT')
                            """)
                    .param("email", email)
                    .param("hash", passwords.encode(password))
                    .update();
        }
    }

    private MvcTestResult signIn(String slug, String password) {
        return mvc.post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", password)
                .with(inTenant(slug))
                .with(csrf())
                .exchange();
    }

    private MvcTestResult withToken(String secret, RequestPostProcessor tenant) {
        return mvc.get()
                .uri("/api/requests/mine")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + secret)
                .with(tenant)
                .exchange();
    }

    private static RequestPostProcessor host(String name) {
        return request -> {
            request.setServerName(name);
            return request;
        };
    }

    private static RequestPostProcessor both(RequestPostProcessor first, RequestPostProcessor second) {
        return request -> second.postProcessRequest(first.postProcessRequest(request));
    }
}
