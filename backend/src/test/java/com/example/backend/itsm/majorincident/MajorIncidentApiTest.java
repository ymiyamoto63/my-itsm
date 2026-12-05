package com.example.backend.itsm.majorincident;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.itsm.majorincident.application.MajorIncidentDesk;
import com.example.backend.itsm.majorincident.domain.ReviewDraft;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class MajorIncidentApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String supportDesk = "";
    private String incidentType = "";
    private String serviceType = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("major.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("major.agent@example.com", "担当の大野", "AGENT");
        alice = signedIn("major.alice@example.com", "アリス", "CUSTOMER");
        supportDesk = "MI" + RUNS.incrementAndGet();
        assertThat(post(
                        "/api/support-desks",
                        Map.of("key", supportDesk, "name", "障害 " + supportDesk, "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        incidentType = type("障害", "INCIDENT");
        serviceType = type("申請", "SERVICE_REQUEST");
    }

    @Test
    void agentsDeclareAMajorIncidentAndReviewItOnceItIsResolved() {
        String key = submit(incidentType, "全社でメールが止まった");

        assertThat(get("/api/requests/" + key + "/major-incident", agent))
                .bodyJson()
                .isLenientlyEqualTo("{\"incident\": null}");
        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"declaredBy\": \"担当の大野\", \"review\": null}");
        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), admin))
                .bodyJson()
                .isLenientlyEqualTo("{\"declaredBy\": \"担当の大野\"}");
        assertThat(mine())
                .containsExactly(Map.of(
                        "key", key,
                        "summary", "全社でメールが止まった",
                        "category", "WAITING_FOR_SUPPORT",
                        "declaredBy", "担当の大野"));
        handOnlyTo(supportDesk, List.of("major.agent@example.com"), admin);
        RequestPostProcessor outsider = signedIn("major.outsider@example.com", "別の担当", "AGENT");
        assertThat(readAll(get("/api/major-incidents", outsider), "$[*].key")).doesNotContain(key);
        assertThat(mine()).hasSize(1);

        assertThat(review(key, "設定の誤り", "変更の手順を見直す", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(review(key, "設定の誤り", "変更の手順を見直す", agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"review\": {\"cause\": \"設定の誤り\", \"actions\": \"変更の手順を見直す\","
                        + " \"reviewedBy\": \"担当の大野\"}}");
        assertThat(get("/api/requests/" + key + "/major-incident", admin))
                .bodyJson()
                .isLenientlyEqualTo("{\"incident\": {\"declaredBy\": \"担当の大野\","
                        + " \"review\": {\"cause\": \"設定の誤り\", \"actions\": \"変更の手順を見直す\"}}}");
        assertThat(mine()).extracting(each -> each.get("category")).containsExactly("RESOLVED");
        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(delete("/api/requests/" + key + "/major-incident", agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete("/api/requests/" + key + "/major-incident", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(review(key, "設定の誤り", "変更の手順を見直す", agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mine()).isEmpty();
    }

    @Test
    void onlyAnIncidentCanBeAMajorIncident() {
        String request = submit(serviceType, "PC がほしい");

        assertThat(put("/api/requests/" + request + "/major-incident", Map.of(), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/requests/" + supportDesk + "-999999/major-incident", Map.of(), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void theReviewIsChecked() {
        String key = submit(incidentType, "VPN が止まった");
        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), agent))
                .hasStatusOk();
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();

        assertThat(review(key, "", "対策", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(review(key, "原因", " ", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(review(key, "あ".repeat(ReviewDraft.LIMIT + 1), "対策", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(review(key, "原因", "あ".repeat(ReviewDraft.LIMIT + 1), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(review(key, "あ".repeat(ReviewDraft.LIMIT), "あ".repeat(ReviewDraft.LIMIT), agent))
                .hasStatusOk();
    }

    @Test
    void customersCannotSeeOrDeclareMajorIncidents() {
        String key = submit(incidentType, "印刷できない");

        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + key + "/major-incident", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/major-incidents", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/requests/" + key + "/major-incident", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(review(key, "原因", "対策", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void incidentsOfClosedSupportDesksDoNotCrowdOutTheOnesAnAgentHandles() {
        String visibleSupportDesk = supportDesk + "V";
        assertThat(post(
                        "/api/support-desks",
                        Map.of("key", visibleSupportDesk, "name", "見える", "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String visibleType = typeIn(visibleSupportDesk, "障害", "INCIDENT");
        String visible = submitIn(visibleSupportDesk, visibleType, "見える障害");
        assertThat(put("/api/requests/" + visible + "/major-incident", Map.of(), agent))
                .hasStatusOk();
        handOnlyTo(supportDesk, List.of("major.agent@example.com"), admin);
        for (int i = 0; i < MajorIncidentDesk.LIST_LIMIT; i++) {
            String hidden = submit(incidentType, "見えない障害 " + i);
            assertThat(put("/api/requests/" + hidden + "/major-incident", Map.of(), agent))
                    .hasStatusOk();
        }

        RequestPostProcessor outsider = signedIn("major.outsider@example.com", "別の担当", "AGENT");
        List<String> seen = readAll(get("/api/major-incidents", outsider), "$[*].key");
        assertThat(seen).contains(visible).noneMatch(key -> key.startsWith(supportDesk + "-"));
    }

    private List<Map<String, String>> mine() {
        MvcTestResult result = get("/api/major-incidents", agent);
        assertThat(result).hasStatusOk();
        List<String> keys = readAll(result, "$[*].key");
        List<Map<String, String>> found = new ArrayList<>();
        for (int index = 0; index < keys.size(); index++) {
            if (keys.get(index).startsWith(supportDesk + "-")) {
                String at = "$[" + index + "]";
                found.add(Map.of(
                        "key", keys.get(index),
                        "summary", read(result, at + ".summary"),
                        "category", read(result, at + ".status.category"),
                        "declaredBy", read(result, at + ".declaredBy")));
            }
        }
        return found;
    }

    private MvcTestResult review(String key, String cause, String actions, RequestPostProcessor as) {
        return put("/api/requests/" + key + "/major-incident/review", Map.of("cause", cause, "actions", actions), as);
    }

    private String type(String name, String category) {
        return typeIn(supportDesk, name, category);
    }

    private String typeIn(String in, String name, String category) {
        return read(
                post(
                        "/api/support-desks/" + in + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit(String typeId, String summary) {
        return submitIn(supportDesk, typeId, summary);
    }

    private String submitIn(String in, String typeId, String summary) {
        MvcTestResult created = post(
                "/api/support-desks/" + in + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
