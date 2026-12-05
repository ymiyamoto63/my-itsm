package com.example.backend.platform.department;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.HashMap;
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
    private RequestPostProcessor customer;
    private String run = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("department.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("department.agent@example.com", "所属 花子", "AGENT");
        customer = signedIn("department.customer@example.com", "顧客", "CUSTOMER");
        run = String.valueOf(RUNS.incrementAndGet());
    }

    @Test
    void adminsKeepDepartmentsWithAHeadAndStaffMembers() {
        String agentId = idOf("department.agent@example.com");
        MvcTestResult created = save(null, " ネットワーク部 " + run, agentId, List.of(agentId));
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");

        assertThat(get("/api/departments/" + id, agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(Map.of(
                        "name",
                        "ネットワーク部 " + run,
                        "head",
                        Map.of("id", agentId, "displayName", "所属 花子"),
                        "members",
                        List.of(Map.of("id", agentId, "displayName", "所属 花子")))));
        assertThat(save(id, "改名した部 " + run, null, List.of())).hasStatusOk();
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
    void onlyAdminsChangeDepartmentsAndCustomersCannotSeeThem() {
        assertThat(save(null, "部 " + run, null, List.of(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/departments", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void membersAreStaffAndTheHeadIsAMember() {
        String agentId = idOf("department.agent@example.com");
        assertThat(save(null, "部 " + run, null, List.of(idOf("department.customer@example.com"))))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, agentId, List.of())).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(save(null, "部 " + run, null, List.of())).hasStatus(HttpStatus.CREATED);
        assertThat(save(null, "部 " + run, null, List.of())).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void onlyMembersOfTheDepartmentHandleItsSupportDesks() {
        String owning = read(save(null, "担当の部 " + run, null, List.of()), "$.id");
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
        assertThat(save(owning, "担当の部 " + run, null, List.of(agentId))).hasStatusOk();
        assertThat(readAll(get("/api/support-desks", agent), "$[*].key")).contains(key);
        assertThat(delete("/api/departments/" + owning, admin)).hasStatus(HttpStatus.CONFLICT);
    }

    private MvcTestResult save(@Nullable String id, String name, @Nullable String head, List<String> members) {
        return save(id, name, head, members, admin);
    }

    private MvcTestResult save(
            @Nullable String id, String name, @Nullable String head, List<String> members, RequestPostProcessor as) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("headId", head);
        body.put("memberIds", members);
        return id == null ? post("/api/departments", body, as) : put("/api/departments/" + id, body, as);
    }
}
