package com.example.backend.servicedesk.requestmove;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RequestMoveApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private RequestPostProcessor stranger;
    private String from = "";
    private String to = "";
    private String fromType = "";
    private String toType = "";
    private String key = "";
    private String customerEmail = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        admin = signedIn("move.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("move" + run + ".agent@example.com", "担当者", "AGENT");
        customerEmail = "move" + run + ".customer@example.com";
        customer = signedIn(customerEmail, "アリス", "CUSTOMER");
        stranger = signedIn("move" + run + ".stranger@example.com", "ボブ", "CUSTOMER");
        from = "MVA" + run;
        to = "MVB" + run;
        fromType = service(from, "移動元 " + run, "相談");
        toType = service(to, "移動先 " + run, "障害の報告");
        key = read(
                post(
                        "/api/services/" + from + "/requests",
                        Map.of("requestTypeId", fromType, "summary", "VPN がつながらない", "details", "", "answers", Map.of()),
                        customer),
                "$.key");
        assertThat(put(
                        "/api/requests/" + key + "/assignee",
                        Map.of("assigneeId", idOf("move" + run + ".agent@example.com")),
                        agent))
                .hasStatusOk();
        assertThat(transition(key, "IN_PROGRESS", agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-85", value = "スタッフは依頼をほかのサービスのリクエストタイプへ移せ、移した依頼は移動先の新しい番号で受付からやり直し、移動の記録はお客様にも見える")
    void aMovedRequestStartsOverInTheDestinationUnderANewKey() {
        MvcTestResult moved = move(key, to, toType, agent);

        assertThat(moved).hasStatusOk();
        String newKey = read(moved, "$.key");
        assertThat(newKey).startsWith(to + "-");
        MvcTestResult request = get("/api/requests/" + newKey, agent);
        assertThat(request).bodyJson().extractingPath("$.itServiceKey").isEqualTo(to);
        assertThat(request).bodyJson().extractingPath("$.requestTypeName").isEqualTo("障害の報告");
        assertThat(request).bodyJson().extractingPath("$.workCategory").isEqualTo("INCIDENT");
        assertThat(request).bodyJson().extractingPath("$.status.category").isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(request).bodyJson().extractingPath("$.assignee").isNull();
        assertThat(request).bodyJson().extractingPath("$.summary").isEqualTo("VPN がつながらない");
        assertThat(get("/api/requests/" + key, agent)).hasStatus(HttpStatus.NOT_FOUND);
        MvcTestResult history = get("/api/requests/" + newKey + "/activity", customer);
        assertThat(history).bodyJson().extractingPath("$[-1].change.type").isEqualTo("MOVED");
        assertThat(history).bodyJson().extractingPath("$[-1].change.from").isEqualTo(key);
        assertThat(history).bodyJson().extractingPath("$[-1].change.to").isEqualTo(newKey);
    }

    @Test
    @Requirement(id = "R69-0-90")
    void aMovedRequestKeepsOnlyTheSlaResultsOfItsDestination() {
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "確認します", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(keptMetricsOf(from)).isEqualTo(1);

        String newKey = read(move(key, to, toType, agent), "$.key");

        assertThat(keptMetricsOf(from)).isZero();
        assertThat(get("/api/requests/" + newKey, agent)).hasStatusOk();
    }

    private long keptMetricsOf(String itService) {
        return jdbc.sql("""
                        SELECT count(*) FROM request_sla_results k
                        JOIN sla_metrics m ON m.id = k.metric_id JOIN services s ON s.id = m.service_id
                        WHERE s.key = :itService
                        """).param("itService", itService).query(Long.class).single();
    }

    @Test
    @Requirement(id = "R69-0-90")
    void aMoveToAnotherDepartmentLeavesTheFormerTeamBehind() {
        String team = read(
                post(
                        teamsOf(from),
                        Map.of(
                                "name",
                                "移動元の班",
                                "memberIds",
                                List.of(idOf("move.admin@example.com")),
                                "assignment",
                                "MANUAL"),
                        admin),
                "$.id");
        assertThat(get(teamsOf(to), admin)).hasStatusOk();
        assertThat(departmentNameOf(to)).isNotEqualTo(departmentNameOf(from));
        assertThat(put("/api/requests/" + key + "/team", Map.of("teamId", team), agent))
                .hasStatusOk();

        assertThat(move(key, to, toType, agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-88", value = "移す前の番号でも、その依頼を見られる人は今の番号にたどり着ける")
    void anyKeyOfARequestLeadsThoseWhoMaySeeItToItsCurrentKey() {
        String newKey = read(move(key, to, toType, agent), "$.key");

        assertThat(read(get("/api/request-keys/" + key, customer), "$.key")).isEqualTo(newKey);
        assertThat(read(get("/api/request-keys/" + key, agent), "$.key")).isEqualTo(newKey);
        assertThat(get("/api/request-keys/" + key, stranger)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(get("/api/request-keys/" + newKey, customer), "$.key")).isEqualTo(newKey);
        assertThat(get("/api/request-keys/" + newKey, stranger)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/request-keys/" + from + "-999999", customer)).hasStatus(HttpStatus.NOT_FOUND);

        handOnlyTo(to, List.of("move.admin@example.com"), admin);
        assertThat(get("/api/request-keys/" + key, agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-86", value = "移動先に選べるのは、報告者が使えるほかのサービスとそのリクエストタイプだけで、名前の順に並ぶ")
    void destinationsAreTheServicesTheReporterMayUse() {
        String closed = "MVC" + RUNS.incrementAndGet();
        service(closed, "契約のみ " + closed, "申請");
        openPortalOnlyTo(closed, List.of(), List.of(), admin);

        MvcTestResult destinations = get("/api/requests/" + key + "/destinations", agent);

        assertThat(destinations).hasStatusOk();
        List<String> keys = readAll(destinations, "$[*].key");
        assertThat(keys).contains(to).doesNotContain(from, closed);
        assertThat(readAll(destinations, "$[?(@.key == '" + to + "')].requestTypes[*].id"))
                .containsExactly(toType);
        assertThat(move(key, closed, typeOf(closed), agent)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-86")
    void aRequestMovesOnlyToAnotherServiceAndOneOfItsTypes() {
        assertThat(move(key, from, fromType, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(move(key, to, fromType, agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(move(key, to, UUID.randomUUID().toString(), agent)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + key, agent)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-87", value = "お客様は依頼を移せない")
    void customersCannotMoveRequests() {
        assertThat(move(key, to, toType, customer)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + key + "/destinations", customer)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-89", value = "仕事の種類が変わる移動では前の種類の記録 (問題・変更の記録、原因の関連付け、重大インシデント) を外し、種類が同じなら残す")
    void aMoveToAnotherKindOfWorkDropsWhatBelongedToTheFormerKind() {
        String problemType = type(from, "問題の調査", "PROBLEM");
        String incidentType = type(from, "障害", "INCIDENT");
        String changeType = type(from, "変更", "CHANGE");
        String problem = submit(from, problemType);
        String incident = submit(from, incidentType, customer);
        String change = submit(from, changeType);
        assertThat(put(
                        "/api/requests/" + problem + "/problem-record",
                        Map.of("rootCause", "ケーブル", "workaround", "再起動", "knownError", true),
                        agent))
                .hasStatusOk();
        assertThat(post(
                        "/api/requests/" + incident + "/links",
                        Map.of("kind", "CAUSED_BY", "target", problem, "closeAsDuplicate", false),
                        agent))
                .hasStatusOk();
        assertThat(put("/api/requests/" + incident + "/major-incident", Map.of(), agent))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + change + "/change-record",
                        Map.of("type", "EMERGENCY", "rollbackPlan", "戻す"),
                        agent))
                .hasStatusOk();

        String consultation = type(to, "相談", "SERVICE_REQUEST");
        String problemBack = roundTrip(problem, toType, problemType);
        String incidentBack = roundTrip(incident, consultation, incidentType);
        String changeBack = roundTrip(change, toType, changeType);

        assertThat(read(get("/api/requests/" + problemBack + "/problem-record", agent), "$.workaround"))
                .isEmpty();
        assertThat(readAll(get("/api/requests/" + incidentBack + "/links", agent), "$[*].kind"))
                .isEmpty();
        assertThat(get("/api/requests/" + incidentBack + "/major-incident", agent))
                .bodyJson()
                .extractingPath("$.incident")
                .isNull();
        assertThat(read(get("/api/requests/" + changeBack + "/change-record", agent), "$.rollbackPlan"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-89")
    void aMoveKeepsTheLinkToTheProblemOfAnIncidentThatStaysAnIncident() {
        String problem = submit(from, type(from, "問題の調査", "PROBLEM"));
        String incident = submit(from, type(from, "障害", "INCIDENT"), customer);
        assertThat(post(
                        "/api/requests/" + incident + "/links",
                        Map.of("kind", "CAUSED_BY", "target", problem, "closeAsDuplicate", false),
                        agent))
                .hasStatusOk();

        assertThat(put("/api/requests/" + incident + "/major-incident", Map.of(), agent))
                .hasStatusOk();

        String moved = read(move(problem, to, type(to, "原因の調査", "PROBLEM"), agent), "$.key");
        String incidentThere = read(move(incident, to, toType, agent), "$.key");

        assertThat(readAll(get("/api/requests/" + incidentThere + "/links", agent), "$[*].key"))
                .containsExactly(moved);
        assertThat(get("/api/requests/" + incidentThere + "/major-incident", agent))
                .bodyJson()
                .extractingPath("$.incident")
                .isNotNull();
    }

    @Test
    @Requirement(id = "R69-0-90", value = "移した依頼は前のサービスのスタッフ用の項目の値・チーム・SLA の結果を持たず、移動先で報告者の契約を当てはめ直す")
    void aMovedRequestForgetsTheStaffAnswersTaskTeamsAndIntakeOfTheFormerService() {
        assertThat(put(
                        "/api/services/" + from + "/staff-fields",
                        Map.of("fields", List.of(Map.of("label", "回線番号", "kind", "SHORT_TEXT", "options", List.of()))),
                        admin))
                .hasStatusOk();
        String field = read(get("/api/services/" + from + "/staff-fields", agent), "$[0].id");
        assertThat(put("/api/requests/" + key + "/staff-fields/" + field, Map.of("value", "L-100"), agent))
                .hasStatusOk();
        Map<String, Object> team = Map.of("name", "回線 " + from, "memberIds", List.of(), "assignment", "MANUAL");
        String teamId = read(post(teamsOf(from), team, admin), "$.id");
        Map<String, Object> task = new HashMap<>();
        task.put("title", "回線を調べる");
        task.put("teamId", teamId);
        assertThat(post("/api/requests/" + key + "/tasks", task, agent)).hasStatus(HttpStatus.CREATED);

        String there = read(move(key, to, toType, agent), "$.key");

        assertThat(get("/api/requests/" + there + "/tasks", agent))
                .bodyJson()
                .extractingPath("$[0].team")
                .isNull();
        assertThat(read(get("/api/requests/" + there + "/intake", agent), "$.service.name"))
                .startsWith("移動先");
        String back = read(move(there, from, fromType, agent), "$.key");
        assertThat(read(get("/api/requests/" + back + "/staff-fields", agent), "$[0].value"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-91", value = "組織への共有は、移動先のサービスがその組織に開いているときだけ残る")
    void sharingStaysOnlyWhereTheDestinationServesTheOrganization() {
        String shared = read(post("/api/organizations", Map.of("name", "共有先 " + from), admin), "$.id");
        String other = read(post("/api/organizations", Map.of("name", "契約先 " + from), admin), "$.id");
        String email = customerEmail;
        assertThat(post("/api/organizations/" + shared + "/members", Map.of("email", email), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/organizations/" + other + "/members", Map.of("email", email), admin))
                .hasStatus(HttpStatus.CREATED);
        assertThat(put("/api/requests/" + key + "/sharing", Map.of("sharedWith", shared), customer))
                .hasStatusOk();

        String open = read(move(key, to, toType, agent), "$.key");
        assertThat(read(get("/api/requests/" + open, agent), "$.sharedWith.id")).isEqualTo(shared);

        String contracted = "MVD" + RUNS.incrementAndGet();
        String contractedType = service(contracted, "契約先だけ " + contracted, "相談");
        openPortalOnlyTo(contracted, List.of(), List.of(other), admin);
        String moved = read(move(open, contracted, contractedType, agent), "$.key");
        assertThat(get("/api/requests/" + moved, agent))
                .bodyJson()
                .extractingPath("$.sharedWith")
                .isNull();
        assertThat(readAll(get("/api/requests/" + moved + "/intake", agent), "$.contracts[?(@.applied == true)]"))
                .hasSize(1);
    }

    @Test
    @Requirement(id = "R69-0-86")
    void destinationsAreSortedByName() {
        String first = "MVE" + RUNS.incrementAndGet();
        service(first, "あいうえお " + first, "相談");

        assertThat(readAll(get("/api/requests/" + key + "/destinations", agent), "$[*].key"))
                .containsSubsequence(first, to);
    }

    private String roundTrip(String request, String typeThere, String typeBack) {
        String there = read(move(request, to, typeThere, agent), "$.key");
        return read(move(there, from, typeBack, agent), "$.key");
    }

    private String submit(String itServiceKey, String type) {
        return submit(itServiceKey, type, agent);
    }

    private String submit(String itServiceKey, String type, RequestPostProcessor reporter) {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/requests",
                        Map.of("requestTypeId", type, "summary", "調べる", "details", "", "answers", Map.of()),
                        reporter),
                "$.key");
    }

    private String type(String itServiceKey, String name, String category) {
        return read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                        admin),
                "$.id");
    }

    private String service(String itServiceKey, String name, String typeName) {
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", name, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        return read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of(
                                "name",
                                typeName,
                                "description",
                                "",
                                "workCategory",
                                typeName.equals("障害の報告") ? "INCIDENT" : "SERVICE_REQUEST",
                                "fields",
                                List.of()),
                        admin),
                "$.id");
    }

    private String typeOf(String itServiceKey) {
        return readAll(get("/api/services/" + itServiceKey + "/request-types", admin), "$[*].id")
                .getFirst();
    }

    private MvcTestResult move(String request, String itService, String type, RequestPostProcessor as) {
        return post("/api/requests/" + request + "/move", Map.of("itServiceKey", itService, "requestTypeId", type), as);
    }
}
