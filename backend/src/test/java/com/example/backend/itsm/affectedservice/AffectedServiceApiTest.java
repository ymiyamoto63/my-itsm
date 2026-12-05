package com.example.backend.itsm.affectedservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.itsm.affectedservice.application.AffectedServices;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AffectedServiceApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String supportDesk = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "-" + System.nanoTime();
        admin = signedIn("affected.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("affected.agent@example.com", "担当者", "AGENT");
        alice = signedIn("affected.alice@example.com", "アリス", "CUSTOMER");
        supportDesk = "SV" + RUNS.get();
        assertThat(post(
                        "/api/support-desks",
                        Map.of("key", supportDesk, "name", "影響 " + run, "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDesk + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void agentsTieServicesToRequestsAndSeeTheOpenRequestsOfAService() {
        String mail = service("メール " + run, "TIER_1");
        String vpn = service("VPN " + run, "TIER_2");
        assertThat(put(
                        "/api/services/" + mail,
                        Map.of(
                                "name",
                                "メール " + run,
                                "description",
                                "",
                                "tier",
                                "TIER_1",
                                "ownerId",
                                idOf("affected.agent@example.com")),
                        admin))
                .hasStatusOk();
        String first = submit("メールが届かない");
        String second = submit("メールが遅い");

        assertThat(readAll(link(first, List.of(vpn, mail), agent), "$[*].name"))
                .containsExactly("メール " + run, "VPN " + run);
        assertThat(readAll(link(second, List.of(mail), agent), "$[*].name")).containsExactly("メール " + run);
        assertThat(readAll(get("/api/requests/" + first + "/services", agent), "$[*].name"))
                .containsExactly("メール " + run, "VPN " + run);
        assertThat(readAll(get("/api/services/" + mail + "/open-requests", agent), "$[*].key"))
                .containsExactly(second, first);
        assertThat(get("/api/services/" + mail + "/open-requests", agent))
                .bodyJson()
                .isLenientlyEqualTo(json.writeValueAsString(List.of(
                        Map.of(
                                "key",
                                second,
                                "summary",
                                "メールが遅い",
                                "workCategory",
                                "INCIDENT",
                                "status",
                                Map.of("category", "WAITING_FOR_SUPPORT")),
                        Map.of("key", first))));
        assertThat(counts()).containsEntry(mail, 2).containsEntry(vpn, 1);

        assertThat(transition(second, "RESOLVED", agent)).hasStatusOk();
        assertThat(readAll(get("/api/services/" + mail + "/open-requests", agent), "$[*].key"))
                .containsExactly(first);
        assertThat(counts()).containsEntry(mail, 1);
        handOnlyTo(supportDesk, List.of("affected.agent@example.com"), admin);
        RequestPostProcessor outsider = signedIn("affected.outsider@example.com", "別の担当者", "AGENT");
        assertThat(readAll(get("/api/services/" + mail + "/open-requests", outsider), "$[*].key"))
                .isEmpty();
        assertThat(readAll(get("/api/services/" + mail + "/open-requests", agent), "$[*].key"))
                .containsExactly(first);

        assertThat(readAll(link(first, List.of(), agent), "$[*].name")).isEmpty();
        assertThat(readAll(get("/api/services/" + vpn + "/open-requests", agent), "$[*].key"))
                .isEmpty();
        assertThat(counts()).doesNotContainKey(vpn).doesNotContainKey(mail);

        assertThat(link(first, List.of(mail), agent)).hasStatusOk();
        assertThat(delete("/api/services/" + mail, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/requests/" + first + "/services", agent), "$[*].name"))
                .isEmpty();
        assertThat(get("/api/services/" + mail + "/open-requests", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aRequestAffectsAtMostTenExistingServices() {
        List<String> ten = IntStream.range(0, AffectedServices.MAX_SERVICES)
                .mapToObj(index -> service("台 " + index + " " + run, "TIER_4"))
                .toList();
        String request = submit("たくさん止まった");

        assertThat(readAll(link(request, ten, agent), "$[*].id")).hasSize(AffectedServices.MAX_SERVICES);
        List<String> eleven = new ArrayList<>(ten);
        eleven.add(service("台 10 " + run, "TIER_4"));
        assertThat(link(request, eleven, agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(request, List.of("00000000-0000-0000-0000-000000000000"), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get("/api/requests/" + request + "/services", agent), "$[*].id"))
                .hasSize(AffectedServices.MAX_SERVICES);
    }

    @Test
    void customersCannotSeeOrChangeTheServicesOfARequest() {
        String mail = service("メール " + run, "TIER_1");
        String request = submit("メールが届かない");

        assertThat(get("/api/requests/" + request + "/services", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(link(request, List.of(mail), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/" + mail + "/open-requests", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/open-request-counts", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(link(supportDesk + "-999999", List.of(mail), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private Map<String, Integer> counts() {
        MvcTestResult result = get("/api/services/open-request-counts", agent);
        assertThat(result).hasStatusOk();
        return JsonPath.read(body(result), "$");
    }

    private MvcTestResult link(String request, List<String> services, RequestPostProcessor as) {
        return put("/api/requests/" + request + "/services", Map.of("serviceIds", services), as);
    }

    private String service(String name, String tier) {
        MvcTestResult created = post("/api/services", Map.of("name", name, "description", "", "tier", tier), admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/support-desks/" + supportDesk + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
