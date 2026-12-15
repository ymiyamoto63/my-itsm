package com.example.backend.platform.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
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
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("workflow.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("workflow.agent@example.com", "担当者", "AGENT");
        customer = signedIn("workflow.customer@example.com", "顧客", "CUSTOMER");
        itServiceKey = "WF" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "流れ", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-210", value = "新しいサービスは「サポート待ち」「対応中」「お客様の返信待ち」「解決済み」「完了」の標準のワークフローで始まる")
    void aNewItServiceStartsWithTheStandardWorkflow() {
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
    @Requirement(id = "R69-0-211", value = "スタッフはワークフローを見られ、変えられるのはサービスの主管部の責任者と管理者だけで、お客様は見られない")
    void staffSeeWorkflowsAndOnlyAdminsAndLeadsChangeThem() {
        assertThat(get(uri(), agent)).hasStatusOk();
        assertThat(put(uri(), standardBody(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(uri(), customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/NOPE/workflow", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-212", value = "ワークフローを変えると、依頼は変えたステータスと遷移に従い、決めた遷移の先にだけ移れる")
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
                List.of(transition(0, 5), transition(1, 3), transition(2, 3), transition(5, 3), transition(3, 4)));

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
    @Requirement(id = "R69-0-213", value = "ワークフローのステータスは 1〜20 個で、最初はサポート待ちの分類、解決済みの分類が要り、どこからも解決に行け、完了からは移れない")
    void rejectsAnInvalidWorkflow() {
        Map<String, Object> noResolution = Map.of(
                "statuses", List.of(status(null, "受付", "WAITING_FOR_SUPPORT")), "initial", 0, "transitions", List.of());
        assertThat(put(uri(), noResolution, admin)).hasStatus(HttpStatus.BAD_REQUEST);

        String otherItService = "WF" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", otherItService, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        List<Map<String, @Nullable Object>> foreign =
                statusesOf(get("/api/services/" + otherItService + "/workflow", admin));
        Map<String, Object> stolen = Map.of("statuses", foreign, "initial", 0, "transitions", toResolution());
        assertThat(put(uri(), stolen, admin)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(get(uri(), admin))
                .bodyJson()
                .extractingPath("$.statuses.length()")
                .isEqualTo(5);
    }

    @Test
    @Requirement(id = "R69-0-214", value = "依頼がいるステータスはワークフローから消せない")
    void keepsAStatusThatRequestsAreIn() {
        submit();
        List<Map<String, @Nullable Object>> statuses = statusesOf(get(uri(), admin));
        List<Map<String, @Nullable Object>> withoutWaiting = new ArrayList<>(statuses.subList(1, 5));
        withoutWaiting.addFirst(status(null, "新しい受付", "WAITING_FOR_SUPPORT"));
        Map<String, Object> body = Map.of("statuses", withoutWaiting, "initial", 0, "transitions", toResolution());

        assertThat(put(uri(), body, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(readAll(get(uri(), admin), "$.statuses[*].name")).contains("サポート待ち");
    }

    @Test
    @Requirement(id = "R69-0-215")
    void statusesCanSwapNames() {
        List<Map<String, @Nullable Object>> statuses = statusesOf(get(uri(), admin));
        statuses.get(1).put("name", "お客様の返信待ち");
        statuses.get(2).put("name", "対応中");
        Map<String, Object> body = Map.of("statuses", statuses, "initial", 0, "transitions", toResolution());

        MvcTestResult updated = put(uri(), body, admin);

        assertThat(updated).hasStatusOk();
        assertThat(readAll(updated, "$.statuses[*].name")).containsExactly("サポート待ち", "お客様の返信待ち", "対応中", "解決済み", "完了");
        assertThat(updated).bodyJson().extractingPath("$.transitions").isEqualTo(toResolution());
    }

    private String uri() {
        return "/api/services/" + itServiceKey + "/workflow";
    }

    private Map<String, Object> standardBody() {
        return Map.of("statuses", statusesOf(get(uri(), admin)), "initial", 0, "transitions", toResolution());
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

    private static List<Map<String, Integer>> toResolution() {
        return List.of(transition(0, 3), transition(1, 3), transition(2, 3));
    }

    private static Map<String, Integer> transition(int from, int to) {
        return Map.of("from", from, "to", to);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "相談したい", "details", "", "answers", Map.of()),
                customer);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
