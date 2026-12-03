package com.example.backend.operator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.operator.application.SignedInOperator;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.domain.TenantId;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class OperatorApiTest extends ApiTest {

    private static final String PASSWORD = "operator-password";
    private static final AtomicInteger RUN = new AtomicInteger();

    @Autowired
    private PasswordEncoder encoder;

    private final String run = UUID.randomUUID().toString().substring(0, 8) + RUN.incrementAndGet();

    @Test
    void operatorsSignInOnlyWhereNoTenantIsChosen() {
        String email = operator();
        RequestPostProcessor operator = signedInOperator(email, PASSWORD);

        assertThat(get("/api/operator/auth/me", operator))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.email")
                .isEqualTo(email);
        assertThat(signInAtTheRoot(email, "wrong-password")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/operator/auth/me", atTheRoot())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/operator/tenants", atTheRoot())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/context", atTheRoot()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.kind")
                .isEqualTo("PLATFORM");
        assertThat(get("/api/context", anonymous()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.kind")
                .isEqualTo("TENANT");
    }

    @Test
    void operatorsSeeNothingInsideATenant() {
        MockHttpSession session = operatorSession(operator(), PASSWORD);

        assertThat(mvc.get().uri("/api/operator/tenants").session(session)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/auth/me").session(session)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/requests/mine").session(session)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/operator/tenants").session(session).with(atTheRoot()))
                .hasStatusOk();
    }

    @Test
    void peopleOfATenantCannotUseTheOperatorScreens() {
        RequestPostProcessor admin = signedIn("operator.admin" + run + "@example.com", "管理者", "ADMIN");
        RequestPostProcessor adminAtTheRoot =
                request -> atTheRoot().postProcessRequest(admin.postProcessRequest(request));

        assertThat(get("/api/operator/tenants", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/operator/tenants", adminAtTheRoot)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(post(
                        "/api/operator/tenants",
                        newTenant("sneaky" + run, "sneaky" + run + "@example.com"),
                        adminAtTheRoot))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/operator/auth/me", adminAtTheRoot)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void operatorsCreateATenantAndInviteItsFirstAdministrator() {
        RequestPostProcessor operator = signedInOperator(operator(), PASSWORD);
        String slug = "new" + run;
        String administrator = "first.admin" + run + "@example.com";

        MvcTestResult created = post("/api/operator/tenants", newTenant(slug, administrator), operator);

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.status").isEqualTo("ACTIVE");
        assertThat(created).bodyJson().extractingPath("$.name").isEqualTo("株式会社 " + slug);
        assertThat(created).bodyJson().extractingPath("$.usage.administrators").isEqualTo(1);
        assertThat(created).bodyJson().extractingPath("$.usage.requests").isEqualTo(0);
        List<ReceivedMail> mails = mailpit.receivedBy(administrator);
        assertThat(mails).hasSize(1);
        assertThat(mails.getFirst().subject()).isEqualTo("サービスデスクの管理者への招待");
        assertThat(mails.getFirst().fromName()).isEqualTo("株式会社 " + slug);
        assertThat(mails.getFirst().text()).contains("http://" + slug + "." + TENANT_DOMAIN + ":8080/account-setup/");
        assertThat(get("/api/auth/me", inTenant(slug))).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/operator/tenants", operator))
                .bodyJson()
                .extractingPath("$[?(@.slug == '" + slug + "')].usage.administrators")
                .isEqualTo(List.of(1));

        assertThat(post("/api/operator/tenants", newTenant(slug, "other" + administrator), operator))
                .hasStatus(HttpStatus.CONFLICT);
        String invalid = "Bad_" + run;
        assertThat(post("/api/operator/tenants", newTenant(invalid, administrator), operator))
                .hasStatus(HttpStatus.BAD_REQUEST);
        String unnamed = "unnamed" + run;
        assertThat(post("/api/operator/tenants", newTenant(unnamed, "  ", "u" + administrator), operator))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/auth/me", inTenant(unnamed))).hasStatus(HttpStatus.NOT_FOUND);
        String withoutAnAdministrator = "nobody" + run;
        assertThat(post("/api/operator/tenants", newTenant(withoutAnAdministrator, "not an email"), operator))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/auth/me", inTenant(withoutAnAdministrator))).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void operatorsInviteAnotherAdministratorOnlyToATenantWithoutOne() {
        RequestPostProcessor operator = signedInOperator(operator(), PASSWORD);
        String slug = "more" + run;
        String id = read(post("/api/operator/tenants", newTenant(slug, "a" + run + "@example.com"), operator), "$.id");
        String second = "b" + run + "@example.com";

        assertThat(post(
                        "/api/operator/tenants/" + id + "/administrators",
                        Map.of("email", second, "displayName", "二人目"),
                        operator))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.usage.administrators")
                .isEqualTo(2);
        assertThat(mailpit.receivedBy(second)).hasSize(1);
        assertThat(post(
                        "/api/operator/tenants/" + id + "/administrators",
                        Map.of("email", second, "displayName", "二人目"),
                        operator))
                .hasStatus(HttpStatus.CONFLICT);
        try (var _ = CurrentTenant.enter(new TenantId(UUID.fromString(id)))) {
            jdbc.sql("UPDATE users SET password_hash = :hash WHERE email = :email")
                    .param("hash", encoder.encode(PASSWORD))
                    .param("email", second)
                    .update();
        }
        String third = "c" + run + "@example.com";
        assertThat(post(
                        "/api/operator/tenants/" + id + "/administrators",
                        Map.of("email", third, "displayName", "三人目"),
                        operator))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(mailpit.receivedBy(third)).isEmpty();
        assertThat(post(
                        "/api/operator/tenants/" + UUID.randomUUID() + "/administrators",
                        Map.of("email", "d" + run + "@example.com", "displayName", "四人目"),
                        operator))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aSuspendedTenantIsClosedUntilItIsResumed() {
        RequestPostProcessor operator = signedInOperator(operator(), PASSWORD);
        String slug = "pause" + run;
        String id = read(post("/api/operator/tenants", newTenant(slug, "p" + run + "@example.com"), operator), "$.id");

        assertThat(put("/api/operator/tenants/" + id + "/status", Map.of("status", "SUSPENDED"), operator))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("SUSPENDED");
        assertThat(get("/api/auth/me", inTenant(slug))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/auth/me", anonymous())).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(put("/api/operator/tenants/" + id + "/status", Map.of("status", "ACTIVE"), operator))
                .hasStatusOk();
        assertThat(get("/api/auth/me", inTenant(slug))).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put(
                        "/api/operator/tenants/" + UUID.randomUUID() + "/status",
                        Map.of("status", "SUSPENDED"),
                        operator))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void operatorsDeleteASuspendedTenantWithAllItsData() {
        RequestPostProcessor operator = signedInOperator(operator(), PASSWORD);
        String slug = "gone" + run;
        String id = read(post("/api/operator/tenants", newTenant(slug, "g" + run + "@example.com"), operator), "$.id");
        TenantId tenant = new TenantId(UUID.fromString(id));
        RequestPostProcessor admin = signedInAt(tenant, slug, "gone.admin" + run + "@example.com", "管理者", "ADMIN");
        assertThat(post("/api/projects", Map.of("key", "GONE", "name", "消える", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(put("/api/settings/branding", Map.of("name", "消える会社"), admin))
                .hasStatusOk();
        Map<String, Long> others = rowsByTable(HOME_TENANT);
        assertThat(rowsByTable(tenant).values().stream()
                        .mapToLong(Long::longValue)
                        .sum())
                .isGreaterThan(5);

        assertThat(post("/api/operator/tenants/" + id + "/deletion", Map.of("slug", slug), operator))
                .hasStatus(HttpStatus.CONFLICT);
        put("/api/operator/tenants/" + id + "/status", Map.of("status", "SUSPENDED"), operator);
        assertThat(post("/api/operator/tenants/" + id + "/deletion", Map.of("slug", "other"), operator))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/operator/tenants/" + id + "/deletion", Map.of("slug", slug), admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(post("/api/operator/tenants/" + id + "/deletion", Map.of("slug", slug), operator))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(rowsByTable(tenant))
                .allSatisfy((table, rows) -> assertThat(rows).as(table).isZero());
        assertThat(rowsByTable(HOME_TENANT)).isEqualTo(others);
        assertThat(get("/api/operator/tenants", operator))
                .bodyJson()
                .extractingPath("$[?(@.slug == '" + slug + "')]")
                .asArray()
                .isEmpty();
        assertThat(post("/api/operator/tenants/" + id + "/deletion", Map.of("slug", slug), operator))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/operator/tenants", newTenant(slug, "again" + run + "@example.com"), operator))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void operatorsChangeTheirPasswordAndOtherSessionsEnd() {
        String email = operator();
        MockHttpSession current = operatorSession(email, PASSWORD);
        MockHttpSession other = operatorSession(email, PASSWORD);
        String changed = "changed-password";

        assertThat(mvc.put()
                        .uri("/api/operator/password")
                        .session(current)
                        .with(atTheRoot())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("currentPassword", "wrong", "password", changed))))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.put()
                        .uri("/api/operator/password")
                        .session(current)
                        .with(atTheRoot())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("currentPassword", PASSWORD, "password", changed))))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/operator/tenants").session(current).with(atTheRoot()))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/operator/tenants").session(other).with(atTheRoot()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(signInAtTheRoot(email, changed)).hasStatus(HttpStatus.NO_CONTENT);
        SecurityContext kept = (SecurityContext) Objects.requireNonNull(
                current.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertThat(Objects.requireNonNull(kept.getAuthentication()).getPrincipal())
                .isInstanceOfSatisfying(
                        SignedInOperator.class,
                        operator -> assertThat(operator.getPassword()).isNull());
    }

    private String operator() {
        String email = "operator" + run + "@example.com";
        jdbc.sql("INSERT INTO operators (email, display_name, password_hash) VALUES (:email, '運営者', :hash)")
                .param("email", email)
                .param("hash", encoder.encode(PASSWORD))
                .update();
        return email;
    }

    private static Map<String, Object> newTenant(String slug, String administrator) {
        return newTenant(slug, "株式会社 " + slug, administrator);
    }

    private static Map<String, Object> newTenant(String slug, String name, String administrator) {
        return Map.of(
                "slug", slug, "name", name, "administrator", Map.of("email", administrator, "displayName", "最初の管理者"));
    }

    private RequestPostProcessor signedInOperator(String email, String password) {
        MockHttpSession session = operatorSession(email, password);
        return request -> {
            request.setSession(session);
            return atTheRoot().postProcessRequest(request);
        };
    }

    private MockHttpSession operatorSession(String email, String password) {
        MvcTestResult result = signInAtTheRoot(email, password);
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        HttpSession session = Objects.requireNonNull(result.getRequest().getSession(false));
        return (MockHttpSession) session;
    }

    private MvcTestResult signInAtTheRoot(String email, String password) {
        return mvc.post()
                .uri("/api/operator/auth/login")
                .with(atTheRoot())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", password)
                .with(csrf())
                .exchange();
    }

    private static RequestPostProcessor atTheRoot() {
        return request -> {
            request.setServerName(TENANT_DOMAIN);
            return request;
        };
    }
}
