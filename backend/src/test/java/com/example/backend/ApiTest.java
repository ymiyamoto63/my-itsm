package com.example.backend;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.example.backend.request.domain.RequestKey;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.domain.ServiceAccountId;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.workflow.application.ProjectWorkflows;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, Mailpit.class, TenantRequests.class})
@SpringBootTest(
        properties = {
            "app.inbound-mail.token=" + ApiTest.INBOUND_MAIL_TOKEN,
            "app.inbound-mail.domain=" + ApiTest.MAIL_DOMAIN,
            "app.automation.schedule=-",
            "app.alert.escalation-schedule=-",
            "app.tenant.domain=" + ApiTest.TENANT_DOMAIN
        })
@AutoConfigureMockMvc
public abstract class ApiTest {

    protected static final String INBOUND_MAIL_TOKEN = "test-inbound-mail-token";
    protected static final String TENANT_DOMAIN = "tenants.test";
    protected static final String MAIL_DOMAIN = "mail.test";
    protected static final String HOME_TENANT_SLUG = "home";
    protected static final String HOME_TENANT_URL = "http://home." + TENANT_DOMAIN + ":8080/";
    protected static final TenantId HOME_TENANT = new TenantId(UUID.fromString("0193a0d0-7b1e-7000-8000-00000000a001"));

    @Autowired
    protected MockMvcTester mvc;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected Mailpit mailpit;

    @Autowired
    protected JsonMapper json;

    @Autowired
    private ProjectWorkflows workflows;

    @Autowired
    private UserDetailsService accounts;

    @Autowired
    private Environment environment;

    private CurrentTenant.@Nullable Scope tenantScope;
    private CurrentTenant.@Nullable Scope serviceAccountScope;

    @BeforeEach
    final void workInTheHomeTenant() throws SQLException {
        try (Connection owner = ownerConnection();
                PreparedStatement insert = owner.prepareStatement(
                        "INSERT INTO tenants (id, slug, name) VALUES (?, ?, ?) ON CONFLICT (id) DO NOTHING")) {
            insert.setObject(1, HOME_TENANT.value());
            insert.setString(2, HOME_TENANT_SLUG);
            insert.setString(3, HOME_TENANT_SLUG);
            insert.executeUpdate();
        }
        tenantScope = CurrentTenant.enter(HOME_TENANT);
        serviceAccountScope = CurrentServiceAccounts.enter(Visibility.everything(Optional.of(defaultServiceAccount())));
    }

    @AfterEach
    final void leaveTheTenant() {
        Objects.requireNonNull(serviceAccountScope).close();
        Objects.requireNonNull(tenantScope).close();
    }

    protected ServiceAccountId defaultServiceAccount() {
        return new ServiceAccountId(jdbc.sql("SELECT id FROM service_accounts WHERE is_default")
                .query(UUID.class)
                .single());
    }

    protected static RequestPostProcessor inTenant(String slug) {
        return request -> {
            request.setServerName(slug + "." + TENANT_DOMAIN);
            return request;
        };
    }

    protected Connection ownerConnection() throws SQLException {
        return DriverManager.getConnection(
                environment.getRequiredProperty("spring.datasource.url"),
                environment.getRequiredProperty("spring.flyway.user"),
                environment.getRequiredProperty("spring.flyway.password"));
    }

    protected Map<String, Long> rowsByTable(TenantId tenant) {
        try (Connection owner = ownerConnection();
                PreparedStatement tables = owner.prepareStatement("""
                        SELECT c.table_name
                        FROM information_schema.columns c
                        JOIN information_schema.tables t
                            ON t.table_schema = c.table_schema AND t.table_name = c.table_name
                        WHERE c.table_schema = 'public' AND c.column_name = 'tenant_id' AND t.table_type = 'BASE TABLE'
                        """);
                PreparedStatement settings = owner.prepareStatement(
                        "SELECT set_config('app.tenant_id', ?, false), set_config('app.service_accounts', 'all', false)")) {
            settings.setString(1, tenant.value().toString());
            settings.execute();
            Map<String, Long> counts = new java.util.TreeMap<>();
            try (ResultSet names = tables.executeQuery()) {
                while (names.next()) {
                    String table = names.getString(1);
                    try (PreparedStatement count =
                            owner.prepareStatement("SELECT count(*) FROM " + table + " WHERE tenant_id = ?")) {
                        count.setObject(1, tenant.value());
                        try (ResultSet result = count.executeQuery()) {
                            result.next();
                            counts.put(table, result.getLong(1));
                        }
                    }
                }
            }
            return counts;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    protected TenantId createTenant(String slug) {
        try (Connection owner = ownerConnection();
                PreparedStatement insert = owner.prepareStatement(
                        "INSERT INTO tenants (slug, name) VALUES (?, ?) ON CONFLICT (slug) DO UPDATE SET slug = EXCLUDED.slug"
                                + " RETURNING id")) {
            insert.setString(1, slug);
            insert.setString(2, slug);
            try (ResultSet created = insert.executeQuery()) {
                created.next();
                return new TenantId(created.getObject(1, UUID.class));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    protected RequestPostProcessor signedIn(String email, String displayName, String role) {
        jdbc.sql("""
                        INSERT INTO users (email, display_name, password_hash, role)
                        VALUES (:email, :name, 'unused', :role)
                        ON CONFLICT (tenant_id, email) DO NOTHING
                        """)
                .param("email", email)
                .param("name", displayName)
                .param("role", role)
                .update();
        return user(accounts.loadUserByUsername(email));
    }

    protected RequestPostProcessor signedInAt(TenantId tenant, String slug, String email, String name, String role) {
        try (var _ = CurrentTenant.enter(tenant)) {
            RequestPostProcessor user = signedIn(email, name, role);
            RequestPostProcessor host = inTenant(slug);
            return request -> host.postProcessRequest(user.postProcessRequest(request));
        }
    }

    protected static RequestPostProcessor anonymous() {
        return request -> request;
    }

    protected String idOf(String email) {
        return jdbc.sql("SELECT id FROM users WHERE email = :email")
                .param("email", email)
                .query(UUID.class)
                .single()
                .toString();
    }

    protected MvcTestResult get(String uri, RequestPostProcessor as) {
        return mvc.get().uri(uri).with(as).exchange();
    }

    protected MvcTestResult post(String uri, Object body, RequestPostProcessor as) {
        return mvc.post()
                .uri(uri)
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    protected MvcTestResult put(String uri, Object body, RequestPostProcessor as) {
        return mvc.put()
                .uri(uri)
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))
                .exchange();
    }

    protected MvcTestResult delete(String uri, RequestPostProcessor as) {
        return mvc.delete().uri(uri).with(as).with(csrf()).exchange();
    }

    protected MvcTestResult transition(String key, String category, RequestPostProcessor as) {
        RequestKey parsed = RequestKey.parse(key);
        UUID statusId = workflows.find(parsed.project()).statuses().stream()
                .filter(status -> status.category().name().equals(category))
                .findFirst()
                .orElseThrow()
                .id()
                .value();
        return post("/api/requests/" + key + "/transitions", Map.of("statusId", statusId), as);
    }

    protected void askForApprovalOnArrival(String projectKey, List<String> approvers, RequestPostProcessor admin) {
        askForApprovalOnArrival(projectKey, approvers, "EVERY_REQUEST", admin);
    }

    protected void askForApprovalOnArrival(
            String projectKey, List<String> approvers, String scope, RequestPostProcessor admin) {
        if (askForApprovalOnArrival(projectKey, approvers, scope, 1, admin) != 200) {
            throw new IllegalStateException("could not ask for approval in " + projectKey);
        }
    }

    protected int askForApprovalOnArrival(
            String projectKey, List<String> approvers, String scope, int needed, RequestPostProcessor admin) {
        String uri = "/api/projects/" + projectKey + "/workflow";
        MvcTestResult workflow = get(uri, admin);
        List<Map<String, Object>> statuses = JsonPath.read(body(workflow), "$.statuses");
        statuses.getFirst()
                .put(
                        "approval",
                        Map.of(
                                "approvers",
                                approvers.stream()
                                        .map(email -> Map.of("email", email))
                                        .toList(),
                                "needed",
                                needed,
                                "approved",
                                1,
                                "declined",
                                3,
                                "scope",
                                scope));
        Map<String, Object> updated = Map.of(
                "statuses",
                statuses,
                "initial",
                JsonPath.read(body(workflow), "$.initial"),
                "transitions",
                JsonPath.read(body(workflow), "$.transitions"));
        return put(uri, updated, admin).getResponse().getStatus();
    }

    protected String serviceAccountOnlyFor(String name, List<String> emails, RequestPostProcessor admin) {
        Map<String, @Nullable Object> account = new HashMap<>();
        account.put("name", name);
        account.put("siteId", read(post("/api/sites", Map.of("name", name), admin), "$.id"));
        account.put("departmentId", null);
        String id = read(post("/api/service-accounts", account, admin), "$.id");
        for (String email : emails) {
            joinServiceAccount(id, email, admin);
            expect(
                    delete(
                            "/api/service-accounts/" + defaultServiceAccount().value() + "/members/" + idOf(email),
                            admin),
                    204,
                    "could not take " + email + " out of the default service account");
        }
        return id;
    }

    protected void joinServiceAccount(String serviceAccount, String email, RequestPostProcessor admin) {
        expect(
                post("/api/service-accounts/" + serviceAccount + "/members", Map.of("email", email), admin),
                201,
                "could not add " + email + " to " + serviceAccount);
    }

    protected String serviceAccountOf(String key) {
        return jdbc.sql("""
                        SELECT r.service_account_id::text FROM service_requests r
                        JOIN service_projects p ON p.id = r.project_id
                        WHERE p.key || '-' || r.number = :key
                        """).param("key", key).query(String.class).single();
    }

    private static void expect(MvcTestResult result, int status, String failure) {
        if (result.getResponse().getStatus() != status) {
            throw new IllegalStateException(failure);
        }
    }

    protected void handOnlyTo(String projectKey, List<String> agentEmails, RequestPostProcessor admin) {
        Map<String, Object> agents = Map.of(
                "access",
                "LISTED",
                "agentIds",
                agentEmails.stream().map(this::idOf).toList());
        if (put("/api/projects/" + projectKey + "/agents", agents, admin)
                        .getResponse()
                        .getStatus()
                != 200) {
            throw new IllegalStateException("could not limit the agents of " + projectKey);
        }
    }

    protected static String read(MvcTestResult result, String path) {
        return JsonPath.read(body(result), path);
    }

    protected static List<String> readAll(MvcTestResult result, String path) {
        return JsonPath.read(body(result), path);
    }

    protected static String body(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
