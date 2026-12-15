package com.example.backend.itsm.majorincident;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.itsm.majorincident.application.MajorIncidentDesk;
import com.example.backend.itsm.majorincident.domain.ReviewDraft;
import java.time.Duration;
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
    private String itService = "";
    private String incidentType = "";
    private String serviceType = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("major.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("major.agent@example.com", "担当の大野", "AGENT");
        alice = signedIn("major.alice@example.com", "アリス", "CUSTOMER");
        itService = "MI" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "障害 " + itService, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        incidentType = type("障害", "INCIDENT");
        serviceType = type("申請", "SERVICE_REQUEST");
    }

    @Test
    @Requirement(id = "R69-0-343", value = "スタッフはまだ解決していないインシデントを重大インシデントと宣言して一覧に出し、解決した後に振り返りを残し、宣言を取り消せる")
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
        handOnlyTo(itService, List.of("major.agent@example.com"), admin);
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
    @Requirement(id = "R69-0-343")
    void onlyAnIncidentCanBeAMajorIncident() {
        String request = submit(serviceType, "PC がほしい");

        assertThat(put("/api/requests/" + request + "/major-incident", Map.of(), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/requests/" + itService + "-999999/major-incident", Map.of(), agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-344", value = "重大インシデントの振り返りには、原因と再発を防ぐ対策の両方を 5000 文字まで書く")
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
    @Requirement(id = "R69-0-346", value = "お客様は重大インシデントを見ることも宣言することもできない")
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
    @Requirement(id = "R69-0-345", value = "エージェントの重大インシデントの一覧には、担当するサービスのものだけが 50 件まで出る")
    void incidentsOfClosedItServicesDoNotCrowdOutTheOnesAnAgentHandles() {
        String visibleItService = itService + "V";
        assertThat(post("/api/services", Map.of("key", visibleItService, "name", "見える", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String visibleType = typeIn(visibleItService, "障害", "INCIDENT");
        String visible = submitIn(visibleItService, visibleType, "見える障害");
        assertThat(put("/api/requests/" + visible + "/major-incident", Map.of(), agent))
                .hasStatusOk();
        handOnlyTo(itService, List.of("major.agent@example.com"), admin);
        for (int i = 0; i < MajorIncidentDesk.LIST_LIMIT; i++) {
            String hidden = submit(incidentType, "見えない障害 " + i);
            assertThat(put("/api/requests/" + hidden + "/major-incident", Map.of(), agent))
                    .hasStatusOk();
        }

        RequestPostProcessor outsider = signedIn("major.outsider@example.com", "別の担当", "AGENT");
        List<String> seen = readAll(get("/api/major-incidents", outsider), "$[*].key");
        assertThat(seen).contains(visible).noneMatch(key -> key.startsWith(itService + "-"));
    }

    @Test
    @Requirement(id = "R69-0-410", value = "重大インシデントの一覧は、重大と宣言した日時の新しい順に並ぶ")
    void majorIncidentsAreListedNewestDeclaredFirst() {
        String first = submit(incidentType, "1 件目に起きた障害");
        String second = submit(incidentType, "2 件目に起きた障害");
        String third = submit(incidentType, "3 件目に起きた障害");

        for (String key : List.of(second, third, first)) {
            time.advance(Duration.ofMinutes(1));
            assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), agent))
                    .hasStatusOk();
        }

        assertThat(mine()).extracting(each -> each.get("key")).containsExactly(first, third, second);
    }

    private List<Map<String, String>> mine() {
        MvcTestResult result = get("/api/major-incidents", agent);
        assertThat(result).hasStatusOk();
        List<String> keys = readAll(result, "$[*].key");
        List<Map<String, String>> found = new ArrayList<>();
        for (int index = 0; index < keys.size(); index++) {
            if (keys.get(index).startsWith(itService + "-")) {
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
        return typeIn(itService, name, category);
    }

    private String typeIn(String in, String name, String category) {
        return read(
                post(
                        "/api/services/" + in + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit(String typeId, String summary) {
        return submitIn(itService, typeId, summary);
    }

    private String submitIn(String in, String typeId, String summary) {
        MvcTestResult created = post(
                "/api/services/" + in + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
