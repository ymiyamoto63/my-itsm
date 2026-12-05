package com.example.backend.platform.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.ArrayList;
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

class WorkflowApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("workflow.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("workflow.agent@example.com", "担当者", "AGENT");
        customer = signedIn("workflow.customer@example.com", "顧客", "CUSTOMER");
        supportDeskKey = "WF" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "流れ", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void aNewSupportDeskStartsWithTheStandardWorkflow() {
        MvcTestResult workflow = get(uri(), admin);

        assertThat(workflow).hasStatusOk();
        assertThat(readAll(workflow, "$.statuses[*].name")).containsExactly("サポート待ち", "対応中", "お客様の返信待ち", "解決済み", "完了");
        assertThat(readAll(workflow, "$.statuses[*].category"))
                .containsExactly("WAITING_FOR_SUPPORT", "IN_PROGRESS", "WAITING_FOR_CUSTOMER", "RESOLVED", "CLOSED");
        assertThat(workflow).bodyJson().extractingPath("$.initial").isEqualTo(0);
        assertThat(workflow)
                .bodyJson()
                .extractingPath("$.transitions")
                .isEqualTo(List.of(
                        transition(0, 1),
                        transition(0, 2),
                        transition(0, 3),
                        transition(1, 0),
                        transition(1, 2),
                        transition(1, 3),
                        transition(2, 1),
                        transition(2, 3),
                        transition(3, 0),
                        transition(3, 4)));
    }

    @Test
    void onlyAdminsManageWorkflows() {
        assertThat(get(uri(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(uri(), standardBody(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(uri(), customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/NOPE/workflow", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void requestsFollowTheEditedWorkflow() {
        List<Map<String, @Nullable Object>> statuses = statusesOf(get(uri(), admin));
        statuses.get(0).put("name", "受付");
        statuses.add(status(null, "承認待ち", "IN_PROGRESS"));
        Map<String, Object> body = Map.of(
                "statuses",
                statuses,
                "initial",
                0,
                "transitions",
                List.of(transition(0, 5), transition(5, 3), transition(3, 4)));

        MvcTestResult updated = put(uri(), body, admin);

        assertThat(updated).hasStatusOk();
        assertThat(readAll(updated, "$.statuses[*].name"))
                .containsExactly("受付", "対応中", "お客様の返信待ち", "解決済み", "完了", "承認待ち");
        assertThat(readAll(updated, "$.statuses[*].id").subList(0, 5))
                .isEqualTo(statuses.subList(0, 5).stream()
                        .map(status -> status.get("id"))
                        .toList());

        String key = submit();
        MvcTestResult request = get("/api/requests/" + key, agent);
        assertThat(request).bodyJson().extractingPath("$.status.name").isEqualTo("受付");
        assertThat(readAll(request, "$.nextStatuses[*].name")).containsExactly("承認待ち");

        String approval = read(updated, "$.statuses[5].id");
        assertThat(post("/api/requests/" + key + "/transitions", Map.of("statusId", approval), agent))
                .hasStatusOk();
        assertThat(get("/api/requests/" + key + "/activity", agent))
                .bodyJson()
                .extractingPath("$[-1].change.to")
                .isEqualTo(Map.of("name", "承認待ち", "category", "IN_PROGRESS"));
        String closed = read(updated, "$.statuses[4].id");
        assertThat(post("/api/requests/" + key + "/transitions", Map.of("statusId", closed), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsAnInvalidWorkflow() {
        Map<String, Object> noResolution = Map.of(
                "statuses", List.of(status(null, "受付", "WAITING_FOR_SUPPORT")), "initial", 0, "transitions", List.of());
        assertThat(put(uri(), noResolution, admin)).hasStatus(HttpStatus.BAD_REQUEST);

        String otherSupportDesk = "WF" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", otherSupportDesk, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        List<Map<String, @Nullable Object>> foreign =
                statusesOf(get("/api/support-desks/" + otherSupportDesk + "/workflow", admin));
        Map<String, Object> stolen = Map.of("statuses", foreign, "initial", 0, "transitions", List.of());
        assertThat(put(uri(), stolen, admin)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(get(uri(), admin))
                .bodyJson()
                .extractingPath("$.statuses.length()")
                .isEqualTo(5);
    }

    @Test
    void keepsAStatusThatRequestsAreIn() {
        submit();
        List<Map<String, @Nullable Object>> statuses = statusesOf(get(uri(), admin));
        List<Map<String, @Nullable Object>> withoutWaiting = new ArrayList<>(statuses.subList(1, 5));
        withoutWaiting.addFirst(status(null, "新しい受付", "WAITING_FOR_SUPPORT"));
        Map<String, Object> body = Map.of("statuses", withoutWaiting, "initial", 0, "transitions", List.of());

        assertThat(put(uri(), body, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(readAll(get(uri(), admin), "$.statuses[*].name")).contains("サポート待ち");
    }

    @Test
    void statusesCanSwapNames() {
        List<Map<String, @Nullable Object>> statuses = statusesOf(get(uri(), admin));
        statuses.get(1).put("name", "お客様の返信待ち");
        statuses.get(2).put("name", "対応中");
        Map<String, Object> body = Map.of("statuses", statuses, "initial", 0, "transitions", List.of());

        MvcTestResult updated = put(uri(), body, admin);

        assertThat(updated).hasStatusOk();
        assertThat(readAll(updated, "$.statuses[*].name")).containsExactly("サポート待ち", "お客様の返信待ち", "対応中", "解決済み", "完了");
        assertThat(updated).bodyJson().extractingPath("$.transitions").isEqualTo(List.of());
    }

    private String uri() {
        return "/api/support-desks/" + supportDeskKey + "/workflow";
    }

    private Map<String, Object> standardBody() {
        return Map.of("statuses", statusesOf(get(uri(), admin)), "initial", 0, "transitions", List.of());
    }

    private List<Map<String, @Nullable Object>> statusesOf(MvcTestResult workflow) {
        List<String> ids = readAll(workflow, "$.statuses[*].id");
        List<String> names = readAll(workflow, "$.statuses[*].name");
        List<String> categories = readAll(workflow, "$.statuses[*].category");
        List<Map<String, @Nullable Object>> statuses = new ArrayList<>();
        for (int index = 0; index < ids.size(); index++) {
            statuses.add(status(ids.get(index), names.get(index), categories.get(index)));
        }
        return statuses;
    }

    private static Map<String, @Nullable Object> status(@Nullable String id, String name, String category) {
        Map<String, @Nullable Object> status = new HashMap<>();
        status.put("id", id);
        status.put("name", name);
        status.put("category", category);
        return status;
    }

    private static Map<String, Integer> transition(int from, int to) {
        return Map.of("from", from, "to", to);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "相談したい", "details", "", "answers", Map.of()),
                customer);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
