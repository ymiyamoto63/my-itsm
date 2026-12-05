package com.example.backend.servicedesk.bulk;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class BulkApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String agentId = "";
    private String supportDeskKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("bulk.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("bulk.agent@example.com", "担当者", "AGENT");
        alice = signedIn("bulk.alice@example.com", "アリス", "CUSTOMER");
        agentId = idOf("bulk.agent@example.com");
        supportDeskKey = "BK" + KEYS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDeskKey, "name", "一括", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void requestsWithoutTheTransitionAreSkipped() {
        String first = submit();
        String second = submit();
        String resolved = submit();
        transition(resolved, "RESOLVED", agent);

        MvcTestResult outcome = bulk(List.of(first, second, resolved), Map.of("type", "STATUS", "status", "解決済み"));

        assertThat(readAll(outcome, "$.updated")).containsExactly(first, second);
        assertThat(readAll(outcome, "$.skipped")).containsExactly(resolved);
        assertThat(read(get("/api/requests/" + second, agent), "$.status.name")).isEqualTo("解決済み");
        assertThat(read(get("/api/requests/" + resolved, agent), "$.status.name"))
                .isEqualTo("解決済み");
    }

    @Test
    void theAssigneeAndPriorityChangeOnEveryRequest() {
        String first = submit();
        String second = submit();

        assertThat(readAll(
                        bulk(List.of(first, second, first), Map.of("type", "ASSIGN", "assigneeId", agentId)),
                        "$.updated"))
                .containsExactly(first, second);
        assertThat(readAll(bulk(List.of(second), Map.of("type", "PRIORITY", "priority", "HIGH")), "$.updated"))
                .containsExactly(second);

        assertThat(read(get("/api/requests/" + first, agent), "$.assignee.displayName"))
                .isEqualTo("担当者");
        assertThat(read(get("/api/requests/" + second, agent), "$.priority")).isEqualTo("HIGH");
        assertThat(read(get("/api/requests/" + first, agent), "$.priority")).isEqualTo("MEDIUM");
        assertThat(readAll(bulk(List.of(first), Map.of("type", "ASSIGN")), "$.updated"))
                .containsExactly(first);
        assertThat(get("/api/requests/" + first, agent))
                .bodyJson()
                .extractingPath("$.assignee")
                .isNull();
    }

    @Test
    void aBulkChangeIsAllOrNothingWhenItIsInvalid() {
        String first = submit();
        String aliceId = idOf("bulk.alice@example.com");

        assertThat(bulk(List.of(first), Map.of("type", "ASSIGN", "assigneeId", aliceId)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(bulk(List.of(first, supportDeskKey + "-999"), Map.of("type", "PRIORITY", "priority", "HIGH")))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(get("/api/requests/" + first, agent), "$.priority")).isEqualTo("MEDIUM");
        assertThat(bulk(List.of(), Map.of("type", "PRIORITY", "priority", "HIGH")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(bulk(
                        IntStream.rangeClosed(1, 51)
                                .mapToObj(n -> supportDeskKey + "-" + n)
                                .toList(),
                        Map.of("type", "PRIORITY", "priority", "HIGH")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(bulk(List.of(first), Map.of("type", "PRIORITY"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(
                        "/api/queue/bulk",
                        Map.of("keys", List.of(first), "change", Map.of("type", "PRIORITY", "priority", "HIGH")),
                        alice))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void fiftyRequestsAreChangedAtOnce() {
        List<String> keys = IntStream.range(0, 50).mapToObj(n -> submit()).toList();

        assertThat(readAll(bulk(keys, Map.of("type", "PRIORITY", "priority", "LOW")), "$.updated"))
                .hasSize(50);
    }

    @Test
    void requestsOfSupportDesksTheAgentDoesNotHandleAreNotFound() {
        String key = submit();
        handOnlyTo(
                supportDeskKey, List.of("bulk.admin@example.com"), signedIn("bulk.admin@example.com", "管理者", "ADMIN"));

        assertThat(bulk(List.of(key), Map.of("type", "PRIORITY", "priority", "HIGH")))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private MvcTestResult bulk(List<String> keys, Map<String, Object> change) {
        return post("/api/queue/bulk", Map.of("keys", keys, "change", change), agent);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "一括の対象", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
