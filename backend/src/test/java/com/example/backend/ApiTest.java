package com.example.backend;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.example.backend.platform.workflow.application.SupportDeskWorkflows;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

@Import({TestcontainersConfiguration.class, Mailpit.class})
@SpringBootTest(
        properties = {
            "app.inbound-mail.token=" + ApiTest.INBOUND_MAIL_TOKEN,
            "app.automation.schedule=-",
            "app.alert.escalation-schedule=-"
        })
@AutoConfigureMockMvc
public abstract class ApiTest {

    protected static final String INBOUND_MAIL_TOKEN = "test-inbound-mail-token";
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
    private SupportDeskWorkflows workflows;

    @Autowired
    private UserDetailsService accounts;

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

    protected String testDepartment() {
        jdbc.sql("INSERT INTO departments (name) VALUES ('テスト主管部') ON CONFLICT DO NOTHING")
                .update();
        return jdbc.sql("SELECT id FROM departments WHERE name = 'テスト主管部'")
                .query(UUID.class)
                .single()
                .toString();
    }

    private Object withDepartment(String uri, Object body) {
        if (!(body instanceof Map<?, ?> fields) || fields.containsKey("departmentId")) {
            return body;
        }
        String department;
        if (uri.equals("/api/support-desks")) {
            department = testDepartment();
        } else if (uri.matches("/api/support-desks/[^/]+")) {
            department = jdbc.sql("SELECT department_id FROM support_desks WHERE key = :key")
                    .param("key", uri.substring("/api/support-desks/".length()))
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
        UUID statusId = workflows.find(parsed.supportDesk()).statuses().stream()
                .filter(status -> status.category().name().equals(category))
                .findFirst()
                .orElseThrow()
                .id()
                .value();
        return post("/api/requests/" + key + "/transitions", Map.of("statusId", statusId), as);
    }

    protected String openPortalOnlyTo(
            String supportDeskKey,
            List<String> customerEmails,
            List<String> organizationIds,
            RequestPostProcessor admin) {
        expect(put("/api/support-desks/" + supportDeskKey + "/portal-access", Map.of("access", "CONTRACTED"), admin));
        String stamp = supportDeskKey + " " + System.nanoTime();
        String service = read(
                expect(post(
                        "/api/services",
                        Map.of(
                                "name",
                                "サポート窓口 " + stamp,
                                "description",
                                "",
                                "tier",
                                "TIER_3",
                                "supportDesk",
                                supportDeskKey),
                        admin)),
                "$.id");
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

    protected void askForApprovalOnArrival(String supportDeskKey, List<String> approvers, RequestPostProcessor admin) {
        askForApprovalOnArrival(supportDeskKey, approvers, "EVERY_REQUEST", admin);
    }

    protected void askForApprovalOnArrival(
            String supportDeskKey, List<String> approvers, String scope, RequestPostProcessor admin) {
        if (askForApprovalOnArrival(supportDeskKey, approvers, scope, 1, admin) != 200) {
            throw new IllegalStateException("could not ask for approval in " + supportDeskKey);
        }
    }

    protected int askForApprovalOnArrival(
            String supportDeskKey, List<String> approvers, String scope, int needed, RequestPostProcessor admin) {
        String uri = "/api/support-desks/" + supportDeskKey + "/workflow";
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

    protected void handOnlyTo(String supportDeskKey, List<String> agentEmails, RequestPostProcessor admin) {
        UUID department = jdbc.sql("INSERT INTO departments (name) VALUES (:name) RETURNING id")
                .param("name", "限られた主管部 " + UUID.randomUUID())
                .query(UUID.class)
                .single();
        for (String email : agentEmails) {
            jdbc.sql(
                            "INSERT INTO department_members (department_id, user_id, role) SELECT :department, id, 'REGULAR' FROM users WHERE email = :email")
                    .param("department", department)
                    .param("email", email)
                    .update();
        }
        jdbc.sql("UPDATE support_desks SET department_id = :department WHERE key = :key")
                .param("department", department)
                .param("key", supportDeskKey)
                .update();
    }

    protected void setDepartmentRole(String supportDeskKey, String email, String role) {
        jdbc.sql("""
                        INSERT INTO department_members (department_id, user_id, role)
                        SELECT d.department_id, u.id, :role FROM support_desks d, users u
                        WHERE d.key = :key AND u.email = :email
                        ON CONFLICT (department_id, user_id) DO UPDATE SET role = EXCLUDED.role
                        """)
                .param("key", supportDeskKey)
                .param("email", email)
                .param("role", role)
                .update();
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
