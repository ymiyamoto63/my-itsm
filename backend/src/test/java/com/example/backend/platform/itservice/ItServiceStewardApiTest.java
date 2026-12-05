package com.example.backend.platform.itservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ItServiceStewardApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor lead;
    private RequestPostProcessor member;
    private RequestPostProcessor outsider;
    private String itServiceKey = "";
    private String leadEmail = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn("steward.admin@example.com", "管理者", "ADMIN");
        leadEmail = "steward" + run + ".lead@example.com";
        String memberEmail = "steward" + run + ".member@example.com";
        lead = signedIn(leadEmail, "責任者", "AGENT");
        member = signedIn(memberEmail, "所属者", "AGENT");
        outsider = signedIn("steward" + run + ".outsider@example.com", "よその責任者", "AGENT");
        itServiceKey = "STW" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "任せる", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        handOnlyTo(itServiceKey, List.of(leadEmail, memberEmail), admin);
        setDepartmentRole(itServiceKey, leadEmail, "LEAD");
    }

    @Test
    void theLeadOfTheDepartmentChangesTheSettingsOfItsServices() {
        String types = "/api/services/" + itServiceKey + "/request-types";
        assertThat(post(types, requestType("相談"), lead)).hasStatus(HttpStatus.CREATED);
        assertThat(post(types, requestType("申請"), member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(types, requestType("申請"), outsider)).hasStatus(HttpStatus.NOT_FOUND);

        String goals = "/api/services/" + itServiceKey + "/sla-metrics";
        Map<String, Object> noGoals = Map.of("metrics", List.of());
        assertThat(put(goals, noGoals, lead)).hasStatusOk();
        assertThat(put(goals, noGoals, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(goals, member)).hasStatusOk();

        String portal = "/api/services/" + itServiceKey + "/portal";
        assertThat(put(portal, Map.of("greeting", "ようこそ", "color", "BLUE"), lead))
                .hasStatusOk();
        assertThat(put(portal, Map.of("greeting", "", "color", "BLUE"), member)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void servicesSayWhetherTheViewerManagesThem() {
        assertThat(get("/api/services/" + itServiceKey, lead))
                .bodyJson()
                .extractingPath("$.manageable")
                .isEqualTo(true);
        assertThat(get("/api/services/" + itServiceKey, member))
                .bodyJson()
                .extractingPath("$.manageable")
                .isEqualTo(false);
        assertThat(get("/api/services/" + itServiceKey, admin))
                .bodyJson()
                .extractingPath("$.manageable")
                .isEqualTo(true);
    }

    @Test
    void onlyAdminsCreateServicesAndMoveThemToAnotherDepartment() {
        String department = read(get("/api/services/" + itServiceKey, admin), "$.departmentId");
        Map<String, Object> renamed = Map.of("name", "任せた", "description", "", "departmentId", department);
        assertThat(put("/api/services/" + itServiceKey, renamed, lead)).hasStatusOk();

        Map<String, Object> moved = Map.of("name", "任せた", "description", "", "departmentId", testDepartment());
        assertThat(put("/api/services/" + itServiceKey, moved, lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/services", Map.of("key", itServiceKey + "X", "name", "新しい", "description", ""), lead))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void theLeadChangesTheTeamsOnCallAndHoursOfTheDepartment() {
        String department = departmentPathOf(itServiceKey);
        Map<String, Object> team = Map.of(
                "name",
                "一次対応",
                "memberIds",
                List.of(idOf(leadEmail)),
                "assignment",
                "MANUAL",
                "requestTypeIds",
                List.of());
        assertThat(post(department + "/teams", team, lead)).hasStatus(HttpStatus.CREATED);
        assertThat(post(department + "/teams", team, member)).hasStatus(HttpStatus.FORBIDDEN);

        String calendar = department + "/calendar";
        String hours = body(get(calendar, lead));
        assertThat(put(calendar, json.readValue(hours, Map.class), lead)).hasStatusOk();
        assertThat(put(calendar, json.readValue(hours, Map.class), member)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void membersWhoDoNotLeadTheDepartmentChangeNoSettings() {
        String service = "/api/services/" + itServiceKey;
        String department = read(get(service, admin), "$.departmentId");
        String missing = "/" + UUID.randomUUID();
        Map<String, Object> details = Map.of("name", "任せる", "description", "", "departmentId", department);
        Map<String, Object> conditions = Map.of(
                "requestTypes", List.of(),
                "priorities", List.of(),
                "statuses", List.of(),
                "workCategories", List.of(),
                "labels", List.of(),
                "assignee", "ANY");
        Map<String, Object> rule = Map.of(
                "name",
                "受付",
                "enabled",
                true,
                "trigger",
                "REQUEST_CREATED",
                "conditions",
                conditions,
                "actions",
                List.of(Map.of("type", "COMMENT", "body", "受付", "internal", false)));
        Map<String, Object> team =
                Map.of("name", "一次対応", "memberIds", List.of(), "assignment", "MANUAL", "requestTypeIds", List.of());

        assertThat(put(service, details, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(service + "/request-types" + missing, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(service + "/email-channel", member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(service + "/webhooks" + missing, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(service + "/alert-integrations" + missing, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(
                        service + "/customer-notices/SUBMITTED",
                        Map.of("enabled", false, "subject", "件名", "body", "本文"),
                        member))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(service + "/customer-notices/SUBMITTED", member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(service + "/automation/rules" + missing, rule, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(service + "/automation/rules" + missing, member)).hasStatus(HttpStatus.FORBIDDEN);
        String teamId = read(post(departmentPathOf(itServiceKey) + "/teams", team, lead), "$.id");
        assertThat(put("/api/teams/" + teamId, team, member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/teams/" + teamId, member)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(put(service, details, lead)).hasStatusOk();
        assertThat(delete(service + "/request-types" + missing, lead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete(service + "/automation/rules" + missing, lead)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/teams/" + teamId, lead)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void anUnknownDepartmentIsNotFoundForItsLead() {
        Map<String, Object> team =
                Map.of("name", "一次対応", "memberIds", List.of(), "assignment", "MANUAL", "requestTypeIds", List.of());

        assertThat(post("/api/departments/" + UUID.randomUUID() + "/teams", team, lead))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private static Map<String, Object> requestType(String name) {
        return Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of());
    }
}
