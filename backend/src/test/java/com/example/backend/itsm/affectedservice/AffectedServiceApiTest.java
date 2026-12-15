package com.example.backend.itsm.affectedservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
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
    private String itService = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "-" + System.nanoTime();
        admin = signedIn("affected.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("affected.agent@example.com", "担当者", "AGENT");
        alice = signedIn("affected.alice@example.com", "アリス", "CUSTOMER");
        itService = "SV" + RUNS.get();
        assertThat(post("/api/services", Map.of("key", itService, "name", "影響 " + run, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-329", value = "スタッフは依頼に影響するサービスを 10 件まで結び付けられ、サービスごとに影響を受けている未解決の依頼とその件数を見られる")
    void agentsTieServicesToRequestsAndSeeTheOpenRequestsOfAService() {
        String mail = service("メール " + run, "TIER_1");
        String vpn = service("VPN " + run, "TIER_2");
        String first = submit("メールが届かない");
        String second = submit("メールが遅い");

        assertThat(readAll(link(first, List.of(vpn, mail), agent), "$[*].name"))
                .containsExactly("メール " + run, "VPN " + run);
        assertThat(readAll(link(second, List.of(mail), agent), "$[*].name")).containsExactly("メール " + run);
        assertThat(readAll(get("/api/requests/" + first + "/services", agent), "$[*].name"))
                .containsExactly("メール " + run, "VPN " + run);
        assertThat(readAll(get("/api/service-catalog/" + mail + "/open-requests", agent), "$[*].key"))
                .containsExactly(second, first);
        assertThat(get("/api/service-catalog/" + mail + "/open-requests", agent))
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
        assertThat(readAll(get("/api/service-catalog/" + mail + "/open-requests", agent), "$[*].key"))
                .containsExactly(first);
        assertThat(counts()).containsEntry(mail, 1);
        handOnlyTo(itService, List.of("affected.agent@example.com"), admin);
        RequestPostProcessor outsider = signedIn("affected.outsider@example.com", "別の担当者", "AGENT");
        assertThat(readAll(get("/api/service-catalog/" + mail + "/open-requests", outsider), "$[*].key"))
                .isEmpty();
        assertThat(readAll(get("/api/service-catalog/" + mail + "/open-requests", agent), "$[*].key"))
                .containsExactly(first);

        assertThat(readAll(link(first, List.of(), agent), "$[*].name")).isEmpty();
        assertThat(readAll(get("/api/service-catalog/" + vpn + "/open-requests", agent), "$[*].key"))
                .isEmpty();
        assertThat(counts()).doesNotContainKey(vpn).doesNotContainKey(mail);
    }

    @Test
    @Requirement(id = "R69-0-329")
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
    @Requirement(id = "R69-0-330", value = "お客様は、依頼の影響するサービスを見ることも変えることもできない")
    void customersCannotSeeOrChangeTheServicesOfARequest() {
        String mail = service("メール " + run, "TIER_1");
        String request = submit("メールが届かない");

        assertThat(get("/api/requests/" + request + "/services", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(link(request, List.of(mail), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/service-catalog/" + mail + "/open-requests", alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/service-catalog/open-request-counts", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(link(itService + "-999999", List.of(mail), agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private Map<String, Integer> counts() {
        MvcTestResult result = get("/api/service-catalog/open-request-counts", agent);
        assertThat(result).hasStatusOk();
        return JsonPath.read(body(result), "$");
    }

    private MvcTestResult link(String request, List<String> services, RequestPostProcessor as) {
        return put("/api/requests/" + request + "/services", Map.of("serviceIds", services), as);
    }

    private String service(String name, String tier) {
        return createService(name, tier, admin);
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
