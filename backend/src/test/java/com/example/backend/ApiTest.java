package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.example.backend.integration.assistant.ScriptedAssistantAgent;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, Mailpit.class, UnmappedRequests.class, ScriptedAssistantAgent.class})
@SpringBootTest(
        properties = {
            "app.inbound-mail.token=" + ApiTest.INBOUND_MAIL_TOKEN,
            "app.inbound-mail.authserv-id=" + ApiTest.MAIL_RELAY,
            "app.automation.schedule=-",
            "app.alert.escalation-schedule=-",
            "app.mail.retry-schedule=-",
            "app.monthly-report.schedule=-",
            "app.recurring-work.schedule=-",
            "app.automation.webhooks.internal-addresses-allowed=true",
            "app.automation.webhooks.plain-http-allowed=true"
        })
@AutoConfigureMockMvc
public abstract class ApiTest {

    protected static final String INBOUND_MAIL_TOKEN = "test-inbound-mail-token";
    protected static final String MAIL_RELAY = "relay.test";
    protected static final String DMARC_PASSED =
            "Authentication-Results: " + MAIL_RELAY + "; spf=pass; dkim=pass; dmarc=pass header.from=example.com\r\n";
    protected static final String SITE_URL = "http://localhost:8080/";

    @Autowired
    protected MockMvcTester mvc;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected Mailpit mailpit;

    @Autowired
    protected JsonMapper json;

    @Autowired
    protected TestClock time;

    @Autowired
    private ItServiceWorkflows workflows;

    @Autowired
    private UserDetailsService accounts;

    private Set<String> brokenBefore = Set.of();

    @BeforeEach
    void startAtTheSystemTime() {
        time.reset();
    }

    @BeforeEach
    void forgetLimitedAttempts() {
        jdbc.sql("DELETE FROM limited_attempts").update();
    }

    @BeforeEach
    void startWithSignUpClosed() {
        jdbc.sql("UPDATE sign_up_settings SET customer_sign_up = false").update();
    }

    @BeforeEach
    void noteRowsBrokenBefore() {
        brokenBefore = DatabaseInvariants.brokenIn(jdbc);
    }

    @AfterEach
    void leaveTheDatabaseConsistent() {
        assertThat(DatabaseInvariants.brokenIn(jdbc)).isSubsetOf(brokenBefore);
    }

    protected RequestPostProcessor signedIn(String email, String displayName, String role) {
        jdbc.sql("""
                        INSERT INTO users (email, display_name, password_hash, role)
                        VALUES (:email, :name, 'unused', :role)
                        ON CONFLICT (email) DO NOTHING
                        """)
                .param("email", email)
                .param("name", displayName)
                .param("role", role.equals("ADMIN") ? "AGENT" : role)
                .update();
        if (role.equals("ADMIN")) {
            jdbc.sql("""
                            INSERT INTO department_members (department_id, user_id, role)
                            SELECT d.id, u.id, 'LEAD' FROM departments d, users u
                            WHERE d.administers_system AND u.email = :email
                            ON CONFLICT DO NOTHING
                            """).param("email", email).update();
        }
        if (!role.equals("CUSTOMER")) {
            jdbc.sql("""
                            INSERT INTO department_members (department_id, user_id, role)
                            SELECT :department, id, 'REGULAR' FROM users WHERE email = :email
                            ON CONFLICT DO NOTHING
                            """)
                    .param("department", UUID.fromString(testDepartment()))
                    .param("email", email)
                    .update();
        }
        return user(accounts.loadUserByUsername(email));
    }

    protected void inOneCompany(String... customerEmails) {
        String name = "同じ会社 " + System.nanoTime();
        UUID company = jdbc.sql("INSERT INTO customer_companies (name) VALUES (:name) RETURNING id")
                .param("name", name)
                .query(UUID.class)
                .single();
        UUID organization = jdbc.sql(
                        "INSERT INTO organizations (name, company_id) VALUES (:name, :company) RETURNING id")
                .param("name", name)
                .param("company", company)
                .query(UUID.class)
                .single();
        for (String email : customerEmails) {
            jdbc.sql("""
                            INSERT INTO organization_members (organization_id, user_id)
                            SELECT :organization, id FROM users WHERE email = :email
                            """)
                    .param("organization", organization)
                    .param("email", email)
                    .update();
        }
    }

    protected String testDepartment() {
        return jdbc.sql("SELECT id FROM departments WHERE administers_system")
                .query(UUID.class)
                .single()
                .toString();
    }

    private Object withDepartment(String uri, Object body) {
        if (!(body instanceof Map<?, ?> fields) || fields.containsKey("departmentId")) {
            return body;
        }
        String department;
        if (uri.equals("/api/services")) {
            department = testDepartment();
        } else if (uri.matches("/api/services/[^/]+")) {
            department = jdbc.sql("SELECT department_id FROM services WHERE key = :key")
                    .param("key", uri.substring("/api/services/".length()))
                    .query(UUID.class)
                    .optional()
                    .map(UUID::toString)
                    .orElseGet(this::testDepartment);
        } else {
            return body;
        }
        Map<Object, Object> completed = new LinkedHashMap<>(fields);
        completed.put("departmentId", department);
        return completed;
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
                .content(json.writeValueAsString(withDepartment(uri, body)))
                .exchange();
    }

    protected MvcTestResult put(String uri, Object body, RequestPostProcessor as) {
        return mvc.put()
                .uri(uri)
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(withDepartment(uri, body)))
                .exchange();
    }

    protected MvcTestResult delete(String uri, RequestPostProcessor as) {
        return mvc.delete().uri(uri).with(as).with(csrf()).exchange();
    }

    protected MvcTestResult transition(String key, String category, RequestPostProcessor as) {
        RequestKey parsed = RequestKey.parse(key);
        UUID statusId = workflows.find(parsed.itService()).statuses().stream()
                .filter(status -> status.category().name().equals(category))
                .findFirst()
                .orElseThrow()
                .id()
                .value();
        return post("/api/requests/" + key + "/transitions", Map.of("statusId", statusId), as);
    }

    protected String openPortalOnlyTo(
            String itServiceKey,
            List<String> customerEmails,
            List<String> organizationIds,
            RequestPostProcessor admin) {
        String stamp = itServiceKey + " " + System.nanoTime();
        requireContracts(itServiceKey);
        String service = serviceIdOf(itServiceKey);
        List<String> contracted = new ArrayList<>(organizationIds);
        if (!customerEmails.isEmpty()) {
            String organization =
                    read(expect(post("/api/organizations", Map.of("name", "契約 " + stamp), admin)), "$.id");
            for (String email : customerEmails) {
                expect(post("/api/organizations/" + organization + "/members", Map.of("email", email), admin));
            }
            contracted.add(organization);
        }
        for (String organization : contracted) {
            expect(post(
                    "/api/contracts",
                    Map.of("serviceId", service, "organizationId", organization, "startsOn", "2000-01-01"),
                    admin));
        }
        return service;
    }

    private static MvcTestResult expect(MvcTestResult result) {
        int status = result.getResponse().getStatus();
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("could not set up the contracts: " + status);
        }
        return result;
    }

    protected void requireContracts(String itServiceKey) {
        UUID department = jdbc.sql("""
                        SELECT department_id FROM services p
                        JOIN departments d ON d.id = p.department_id AND d.administers_system
                        WHERE p.key = :key
                        """)
                .param("key", itServiceKey)
                .query(UUID.class)
                .optional()
                .orElse(null);
        if (department != null) {
            UUID contracted = insertDepartment("契約制の主管部 " + itServiceKey + " " + System.nanoTime());
            jdbc.sql("""
                            INSERT INTO department_members (department_id, user_id, role)
                            SELECT :contracted, user_id, role FROM department_members WHERE department_id = :department
                            """)
                    .param("contracted", contracted)
                    .param("department", department)
                    .update();
            jdbc.sql("UPDATE services SET department_id = :contracted WHERE key = :key")
                    .param("contracted", contracted)
                    .param("key", itServiceKey)
                    .update();
        }
    }

    private UUID insertDepartment(String name) {
        UUID department = jdbc.sql("INSERT INTO departments (name) VALUES (:name) RETURNING id")
                .param("name", name)
                .query(UUID.class)
                .single();
        jdbc.sql("INSERT INTO department_calendars (department_id, time_zone) VALUES (:department, 'Asia/Tokyo')")
                .param("department", department)
                .update();
        jdbc.sql("""
                        INSERT INTO department_working_hours (department_id, day_of_week, start_time, end_time)
                        SELECT :department, day, TIME '09:00', TIME '18:00'
                        FROM unnest(ARRAY['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY']) AS day
                        """).param("department", department).update();
        return department;
    }

    protected String calendarOf(String itServiceKey) {
        return "/api/departments/" + ownDepartmentOf(itServiceKey) + "/calendar";
    }

    protected String teamsOf(String itServiceKey) {
        return "/api/departments/" + ownDepartmentOf(itServiceKey) + "/teams";
    }

    protected String departmentPathOf(String itServiceKey) {
        return "/api/departments/" + ownDepartmentOf(itServiceKey);
    }

    protected String departmentNameOf(String itServiceKey) {
        return jdbc.sql("SELECT d.name FROM services s JOIN departments d ON d.id = s.department_id WHERE s.key = :key")
                .param("key", itServiceKey)
                .query(String.class)
                .single();
    }

    private UUID ownDepartmentOf(String itServiceKey) {
        if (isOpen(itServiceKey)) {
            requireContracts(itServiceKey);
            contractEveryCustomer(itServiceKey);
        }
        return jdbc.sql("SELECT department_id FROM services WHERE key = :key")
                .param("key", itServiceKey)
                .query(UUID.class)
                .single();
    }

    protected void openToEveryone(String itServiceKey) {
        jdbc.sql("""
                        INSERT INTO department_members (department_id, user_id, role)
                        SELECT CAST(:department AS uuid), m.user_id, 'REGULAR'
                        FROM services p JOIN department_members m ON m.department_id = p.department_id
                        WHERE p.key = :key
                        ON CONFLICT DO NOTHING
                        """)
                .param("department", testDepartment())
                .param("key", itServiceKey)
                .update();
        jdbc.sql("UPDATE services SET department_id = CAST(:department AS uuid) WHERE key = :key")
                .param("department", testDepartment())
                .param("key", itServiceKey)
                .update();
    }

    protected static String uniqueItServiceKey() {
        String stamp = Long.toString(System.nanoTime(), 36).toUpperCase(Locale.ROOT);
        return "S" + stamp.substring(Math.max(0, stamp.length() - 9));
    }

    protected String createService(String name, String tier, RequestPostProcessor admin) {
        String key = uniqueItServiceKey();
        expect(post("/api/services", Map.of("key", key, "name", name, "description", ""), admin));
        requireContracts(key);
        String id = serviceIdOf(key);
        if (!tier.equals("TIER_3")) {
            expect(put("/api/service-catalog/" + id + "/tier", Map.of("tier", tier), admin));
        }
        return id;
    }

    protected String serviceIdOf(String itServiceKey) {
        return jdbc.sql("SELECT id FROM services WHERE key = :key")
                .param("key", itServiceKey)
                .query(UUID.class)
                .single()
                .toString();
    }

    protected String itServiceKeyOf(String serviceId) {
        return jdbc.sql("SELECT key FROM services WHERE id = :id")
                .param("id", UUID.fromString(serviceId))
                .query(String.class)
                .single();
    }

    protected void askForApprovalOnArrival(String itServiceKey, List<String> approvers, RequestPostProcessor admin) {
        askForApprovalOnArrival(itServiceKey, approvers, "EVERY_REQUEST", admin);
    }

    protected void askForApprovalOnArrival(
            String itServiceKey, List<String> approvers, String scope, RequestPostProcessor admin) {
        if (askForApprovalOnArrival(itServiceKey, approvers, scope, 1, admin) != 200) {
            throw new IllegalStateException("could not ask for approval in " + itServiceKey);
        }
    }

    protected int askForApprovalOnArrival(
            String itServiceKey, List<String> approvers, String scope, int needed, RequestPostProcessor admin) {
        String uri = "/api/services/" + itServiceKey + "/workflow";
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

    protected void handOnlyTo(String itServiceKey, List<String> agentEmails, RequestPostProcessor admin) {
        boolean open = isOpen(itServiceKey);
        UUID department =
                soleDepartmentOf(itServiceKey).orElseGet(() -> insertDepartment("限られた主管部 " + UUID.randomUUID()));
        jdbc.sql("""
                        DELETE FROM department_members m USING users u
                        WHERE m.department_id = :department AND u.id = m.user_id AND u.email <> ALL(:emails)
                        """)
                .param("department", department)
                .param("emails", agentEmails.toArray(String[]::new))
                .update();
        for (String email : agentEmails) {
            jdbc.sql("""
                            INSERT INTO department_members (department_id, user_id, role)
                            SELECT :department, id, 'REGULAR' FROM users WHERE email = :email
                            ON CONFLICT (department_id, user_id) DO NOTHING
                            """).param("department", department).param("email", email).update();
        }
        jdbc.sql("UPDATE services SET department_id = :department WHERE key = :key")
                .param("department", department)
                .param("key", itServiceKey)
                .update();
        if (open) {
            contractEveryCustomer(itServiceKey);
        }
    }

    private Optional<UUID> soleDepartmentOf(String itServiceKey) {
        return jdbc.sql("""
                        SELECT d.id FROM services s JOIN departments d ON d.id = s.department_id
                        WHERE s.key = :key AND NOT d.administers_system
                          AND (SELECT count(*) FROM services other WHERE other.department_id = d.id) = 1
                        """).param("key", itServiceKey).query(UUID.class).optional();
    }

    protected void setDepartmentRole(String itServiceKey, String email, String role) {
        if (!role.equals("REGULAR") && isOpen(itServiceKey)) {
            requireContracts(itServiceKey);
            contractEveryCustomer(itServiceKey);
        }
        jdbc.sql("""
                        INSERT INTO department_members (department_id, user_id, role)
                        SELECT d.department_id, u.id, :role FROM services d, users u
                        WHERE d.key = :key AND u.email = :email
                        ON CONFLICT (department_id, user_id) DO UPDATE SET role = EXCLUDED.role
                        """)
                .param("key", itServiceKey)
                .param("email", email)
                .param("role", role)
                .update();
    }

    private boolean isOpen(String itServiceKey) {
        return jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1 FROM services p
                            JOIN departments d ON d.id = p.department_id AND d.administers_system
                            WHERE p.key = :key
                        )
                        """).param("key", itServiceKey).query(Boolean.class).single();
    }

    private void contractEveryCustomer(String itServiceKey) {
        String name = "すべてのお客様 " + System.nanoTime();
        UUID company = jdbc.sql("INSERT INTO customer_companies (name) VALUES (:name) RETURNING id")
                .param("name", name)
                .query(UUID.class)
                .single();
        UUID organization = jdbc.sql(
                        "INSERT INTO organizations (name, company_id) VALUES (:name, :company) RETURNING id")
                .param("name", name)
                .param("company", company)
                .query(UUID.class)
                .single();
        jdbc.sql("""
                        INSERT INTO organization_members (organization_id, user_id)
                        SELECT :organization, id FROM users WHERE role = 'CUSTOMER'
                        """).param("organization", organization).update();
        jdbc.sql("""
                        INSERT INTO contracts (service_id, company_id, starts_on, plan_id)
                        SELECT p.id, :company, DATE '2000-01-01', pl.id
                        FROM services p
                        JOIN service_plans pl ON pl.service_id = p.id AND pl.position = 0
                        WHERE p.key = :key
                        """).param("company", company).param("key", itServiceKey).update();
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

    protected static List<Integer> atOnce(Supplier<MvcTestResult> first, Supplier<MvcTestResult> second) {
        CountDownLatch start = new CountDownLatch(1);
        List<CompletableFuture<MvcTestResult>> runs = List.of(first, second).stream()
                .map(call -> CompletableFuture.supplyAsync(() -> {
                    try {
                        start.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    }
                    return call.get();
                }))
                .toList();
        start.countDown();
        return runs.stream().map(run -> run.join().getResponse().getStatus()).toList();
    }
}
