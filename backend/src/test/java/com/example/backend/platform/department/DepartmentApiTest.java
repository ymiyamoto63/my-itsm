package com.example.backend.platform.department;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class DepartmentApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor lead;
    private RequestPostProcessor customer;
    private String run = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("department.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("department.agent@example.com", "所属 花子", "AGENT");
        lead = signedIn("department.lead@example.com", "責任 太郎", "AGENT");
        customer = signedIn("department.customer@example.com", "顧客", "CUSTOMER");
        run = String.valueOf(RUNS.incrementAndGet());
    }

    @Test
    void adminsKeepDepartmentsWithMembersInRoles() {
        String agentId = idOf("department.agent@example.com");
        MvcTestResult created = save(null, " ネットワーク部 " + run, List.of(member(agentId, "CONTRACT")), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");

        assertThat(get("/api/departments/" + id, agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "name",
                        "ネットワーク部 " + run,
                        "members",
                        List.of(Map.of("id", agentId, "displayName", "所属 花子", "role", "CONTRACT")))));
        assertThat(save(id, "改名した部 " + run, List.of(), admin)).hasStatusOk();
        assertThat(readAll(get("/api/departments", agent), "$[*].name")).contains("改名した部 " + run);

        assertThat(get("/api/audit-log?area=USERS", admin))
                .bodyJson()
                .extractingPath("$.entries[*].action")
                .asArray()
                .contains("DEPARTMENT_CREATED", "DEPARTMENT_CHANGED");
        assertThat(delete("/api/departments/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/departments/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void leadsChangeTheMembersOfTheirOwnDepartmentOnly() {
        String leadId = idOf("department.lead@example.com");
        String agentId = idOf("department.agent@example.com");
        String led = read(save(null, "責任の部 " + run, List.of(member(leadId, "LEAD")), admin), "$.id");
        String other = read(save(null, "ほかの部 " + run, List.of(member(agentId, "REGULAR")), admin), "$.id");

        List<Map<String, String>> both = List.of(member(leadId, "LEAD"), member(agentId, "REGULAR"));
        assertThat(save(led, "責任の部 " + run, both, lead)).hasStatusOk();
        assertThat(save(led, "改名 " + run, both, lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(save(other, "ほかの部 " + run, both, lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(save(led, "責任の部 " + run, both, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(save(null, "新しい部 " + run, List.of(), lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/departments/" + led, lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/departments", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void membersAreStaffListedOnce() {
        String agentId = idOf("department.agent@example.com");
        assertThat(save(null, "部 " + run, List.of(member(idOf("department.customer@example.com"), "REGULAR")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, List.of(member(agentId, "REGULAR"), member(agentId, "LEAD")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, List.of(member(agentId, "BOSS")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, List.of(), admin)).hasStatus(HttpStatus.CREATED);
        assertThat(save(null, "部 " + run, List.of(), admin)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void onlyMembersOfTheDepartmentHandleItsSupportDesks() {
        String owning = read(save(null, "担当の部 " + run, List.of(), admin), "$.id");
        String key = "DP" + run;
        assertThat(post(
                        "/api/support-desks",
                        Map.of("key", key, "name", "部の窓口", "description", "", "departmentId", owning),
                        admin))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.departmentId")
                .isEqualTo(owning);
        assertThat(readAll(get("/api/support-desks", agent), "$[*].key")).doesNotContain(key);

        String agentId = idOf("department.agent@example.com");
        assertThat(save(owning, "担当の部 " + run, List.of(member(agentId, "CONTRACT")), admin))
                .hasStatusOk();
        assertThat(readAll(get("/api/support-desks", agent), "$[*].key")).contains(key);
        assertThat(delete("/api/departments/" + owning, admin)).hasStatus(HttpStatus.CONFLICT);
    }

    private static Map<String, String> member(String userId, String role) {
        return Map.of("userId", userId, "role", role);
    }

    private MvcTestResult save(
            @Nullable String id, String name, List<Map<String, String>> members, RequestPostProcessor as) {
        Map<String, Object> body = Map.of("name", name, "members", members);
        return id == null ? post("/api/departments", body, as) : put("/api/departments/" + id, body, as);
    }
}
