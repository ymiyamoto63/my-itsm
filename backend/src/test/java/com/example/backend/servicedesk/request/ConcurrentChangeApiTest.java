package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ConcurrentChangeApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ItServiceWorkflows workflows;

    private RequestPostProcessor customer;
    private RequestPostProcessor first;
    private RequestPostProcessor second;
    private String firstId = "";
    private String secondId = "";
    private String key = "";

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("concurrent.admin@example.com", "管理者", "ADMIN");
        first = signedIn("concurrent.first@example.com", "先の担当者", "AGENT");
        second = signedIn("concurrent.second@example.com", "後の担当者", "AGENT");
        customer = signedIn("concurrent.customer@example.com", "お客様", "CUSTOMER");
        firstId = idOf("concurrent.first@example.com");
        secondId = idOf("concurrent.second@example.com");
        String itService = "CC" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "同時の変更", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String type = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        key = read(
                post(
                        "/api/services/" + itService + "/requests",
                        Map.of("requestTypeId", type, "summary", "PC が遅い", "details", "", "answers", Map.of()),
                        customer),
                "$.key");
    }

    @Test
    @Requirement(id = "R69-0-12", value = "依頼のステータス・担当者・優先度・ラベルは、見ていたときからほかの人が変えていれば変えず、競合として断る")
    void aChangeMadeFromAStaleViewOfTheAssigneeIsRefused() {
        assertThat(assign(firstId, seenAssignee(null), first)).hasStatusOk();

        assertThat(assign(secondId, seenAssignee(null), second)).hasStatus(HttpStatus.CONFLICT);
        assertThat(read(get("/api/requests/" + key, first), "$.assignee.id")).isEqualTo(firstId);

        assertThat(assign(secondId, seenAssignee(firstId), second)).hasStatusOk();
        assertThat(assign(firstId, null, first)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-12")
    void ofTwoChangesSentAtOnceFromTheSameViewOnlyOneIsSaved() {
        List<Integer> statuses;
        try (ExecutorService senders = Executors.newFixedThreadPool(2)) {
            var fromFirst = CompletableFuture.supplyAsync(() -> assign(firstId, seenAssignee(null), first), senders);
            var fromSecond = CompletableFuture.supplyAsync(() -> assign(secondId, seenAssignee(null), second), senders);
            statuses = List.of(
                    fromFirst.join().getResponse().getStatus(),
                    fromSecond.join().getResponse().getStatus());
        }

        assertThat(statuses).containsExactlyInAnyOrder(HttpStatus.OK.value(), HttpStatus.CONFLICT.value());
    }

    @Test
    @Requirement(id = "R69-0-12")
    void priorityAndLabelsAreCheckedAgainstWhatWasSeenToo() {
        assertThat(put(
                        "/api/requests/" + key + "/priority",
                        Map.of("priority", "HIGH", "seen", Map.of("priority", "MEDIUM")),
                        first))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + key + "/priority",
                        Map.of("priority", "LOW", "seen", Map.of("priority", "MEDIUM")),
                        second))
                .hasStatus(HttpStatus.CONFLICT);

        assertThat(put(
                        "/api/requests/" + key + "/labels",
                        Map.of("labels", List.of("vpn"), "seen", Map.of("labels", List.of())),
                        first))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + key + "/labels",
                        Map.of("labels", List.of("pc"), "seen", Map.of("labels", List.of())),
                        second))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(put(
                        "/api/requests/" + key + "/labels",
                        Map.of("labels", List.of("pc", "vpn"), "seen", Map.of("labels", List.of("vpn"))),
                        second))
                .hasStatusOk();
    }

    @Test
    @Requirement(id = "I14", value = "同じ依頼への操作は依頼の行をロックして順に動き、同時のステータスの変更でお客様の返信が取り消されない")
    void aReplySentWhileTheStatusChangesIsKept() throws InterruptedException {
        assertThat(transition(key, "WAITING_FOR_CUSTOMER", first)).hasStatusOk();
        UUID inProgress = statusOf(StatusCategory.IN_PROGRESS);
        CountDownLatch changed = new CountDownLatch(1);

        CompletableFuture<Void> changing = CompletableFuture.runAsync(() -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> {
                    jdbc.sql("""
                                    UPDATE service_requests SET status_id = :to
                                    WHERE id = (SELECT r.id FROM service_requests r JOIN services s ON s.id = r.service_id
                                        WHERE s.key || '-' || r.number = :key)
                                    """).param("to", inProgress).param("key", key).update();
                    changed.countDown();
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
        changed.await();
        MvcTestResult reply = post("/api/requests/" + key + "/replies", Map.of("body", "再起動しました"), customer);
        changing.join();

        assertThat(reply).hasStatus(HttpStatus.CREATED);
        assertThat(readAll(get("/api/requests/" + key + "/activity", first), "$[*].change.body"))
                .contains("再起動しました");
        assertThat(read(get("/api/requests/" + key, first), "$.status.category"))
                .isEqualTo("IN_PROGRESS");
    }

    private UUID statusOf(StatusCategory category) {
        return workflows.find(RequestKey.parse(key).itService()).statuses().stream()
                .filter(status -> status.category() == category)
                .findFirst()
                .orElseThrow()
                .id()
                .value();
    }

    private MvcTestResult assign(
            @Nullable String assignee, @Nullable Map<String, @Nullable Object> seen, RequestPostProcessor as) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("assigneeId", assignee);
        if (seen != null) {
            body.put("seen", seen);
        }
        return put("/api/requests/" + key + "/assignee", body, as);
    }

    private static Map<String, @Nullable Object> seenAssignee(@Nullable String assignee) {
        Map<String, @Nullable Object> seen = new HashMap<>();
        seen.put("assigneeId", assignee);
        return seen;
    }
}
