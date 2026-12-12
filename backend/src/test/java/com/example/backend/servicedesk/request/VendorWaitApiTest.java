package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.jayway.jsonpath.JsonPath;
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

class VendorWaitApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String itServiceKey = "";
    private String typeId = "";
    private String vendorStatus = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "v" + System.nanoTime();
        admin = signedIn("vendor.admin@example.com", "管理者", "ADMIN");
        agent = signedIn(agentEmail(), "担当者", "AGENT");
        alice = signedIn("vendor.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "委託先", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        vendorStatus = addVendorStatus();
    }

    @Test
    @Requirement(id = "R60-1-1", value = "ステータスの分類「委託先の対応待ち」の依頼にお客様が返信しても、ステータスは変わらず、担当者にメールで知らせる")
    void aCustomerReplyLeavesTheRequestWaitingForTheVendorAndTellsTheAssignee() {
        String key = waitingForTheVendor();

        assertThat(post("/api/requests/" + key + "/replies", Map.of("body", "まだでしょうか"), alice))
                .hasStatus(HttpStatus.CREATED);

        MvcTestResult request = get("/api/requests/" + key, agent);
        assertThat(read(request, "$.status.name")).isEqualTo("委託先の対応待ち");
        assertThat(read(request, "$.status.category")).isEqualTo("WAITING_FOR_VENDOR");
        assertThat(mailpit.receivedBy(agentEmail()))
                .extracting(ReceivedMail::text)
                .anySatisfy(text -> assertThat(text).contains("まだでしょうか"));
    }

    @Test
    @Requirement(id = "R60-1-2", value = "委託先の対応待ちの間も、報告者は返信と解決ができる")
    void theCustomerStillRepliesAndResolvesWhileTheRequestWaitsForTheVendor() {
        String key = waitingForTheVendor();

        assertThat(readAll(get("/api/requests/" + key, alice), "$.reporterActions"))
                .containsExactlyInAnyOrder("REPLY", "RESOLVE");
    }

    @Test
    @Requirement(id = "R60-1-3", value = "SLA の指標は、委託先の対応待ちの間を止めておける")
    void anSlaClockPausesWhileTheRequestWaitsForTheVendor() {
        String metrics = "/api/services/" + itServiceKey + "/sla-metrics";
        Map<String, Object> resolution = new HashMap<>(Map.of(
                "name",
                "解決",
                "startsOn",
                "REQUEST_CREATED",
                "stopsOn",
                "RESOLVED",
                "pausedIn",
                List.of("WAITING_FOR_CUSTOMER", "WAITING_FOR_VENDOR"),
                "goals",
                List.of(Map.of("priority", "MEDIUM", "targetMinutes", 480))));
        assertThat(put(metrics, Map.of("metrics", List.of(resolution)), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.metrics[0].pausedIn")
                .asArray()
                .containsExactly("WAITING_FOR_CUSTOMER", "WAITING_FOR_VENDOR");

        String key = waitingForTheVendor();

        assertThat(mvc.get().uri("/api/sla?requests=" + key).with(agent).exchange())
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"clocks": [{"metric": "解決", "phase": "PAUSED"}]}]
                        """);
    }

    private String waitingForTheVendor() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "回線が遅い " + run, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String key = read(created, "$.key");
        assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", idOf(agentEmail())), agent))
                .hasStatusOk();
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();
        assertThat(post("/api/requests/" + key + "/transitions", Map.of("statusId", vendorStatus), agent))
                .hasStatusOk();
        return key;
    }

    private String addVendorStatus() {
        String uri = "/api/services/" + itServiceKey + "/workflow";
        MvcTestResult workflow = get(uri, admin);
        List<Map<String, @Nullable Object>> statuses = new ArrayList<>(JsonPath.read(body(workflow), "$.statuses"));
        Map<String, @Nullable Object> vendor = new HashMap<>();
        vendor.put("id", null);
        vendor.put("name", "委託先の対応待ち");
        vendor.put("category", "WAITING_FOR_VENDOR");
        statuses.add(vendor);
        List<Map<String, Object>> transitions = new ArrayList<>(JsonPath.read(body(workflow), "$.transitions"));
        transitions.add(Map.of("from", 1, "to", statuses.size() - 1));
        transitions.add(Map.of("from", statuses.size() - 1, "to", 1));
        Object initial = JsonPath.read(body(workflow), "$.initial");
        MvcTestResult updated =
                put(uri, Map.of("statuses", statuses, "initial", initial, "transitions", transitions), admin);
        assertThat(updated).hasStatusOk();
        return read(updated, "$.statuses[" + (statuses.size() - 1) + "].id");
    }

    private String agentEmail() {
        return "vendor.agent@example.com";
    }
}
