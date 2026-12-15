package com.example.backend.itsm.requestannouncement;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RequestAnnouncementApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String itService = "";

    @BeforeEach
    void setUp() {
        run = String.valueOf(RUNS.incrementAndGet());
        admin = signedIn("announce.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("announce.agent@example.com", "担当者", "AGENT");
        alice = signedIn("announce.alice@example.com", "アリス", "CUSTOMER");
        itService = "RA" + run;
        assertThat(post("/api/services", Map.of("key", itService, "name", "回線 " + itService, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-352", value = "管理者はインシデントと変更の依頼からお客様へのお知らせを出せ、スタッフはその依頼から出したお知らせを依頼の画面で見られる")
    void adminsAnnounceAnIncidentOrAChangeAndStaffSeeTheAnnouncementsOfTheRequest() {
        String incident = submit("INCIDENT", "回線が切れた");
        String change = submit("CHANGE", "回線を切り替える");

        String organization = read(post("/api/organizations", Map.of("name", "回線の顧客 " + run), admin), "$.id");
        Map<String, Object> outage = body("OUTAGE");
        outage.put("customers", List.of(Map.of("kind", "ORGANIZATION", "id", organization)));
        MvcTestResult announced = post("/api/requests/" + incident + "/announcements", outage, admin);
        assertThat(announced).hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + change + "/announcements", body("MAINTENANCE"), admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(readAll(get("/api/requests/" + incident + "/announcements", agent), "$[*].id"))
                .containsExactly(read(announced, "$.id"));
        assertThat(readAll(get("/api/requests/" + incident + "/announcements", agent), "$[*].tone"))
                .containsExactly("OUTAGE");
        assertThat(readAll(get("/api/requests/" + change + "/announcements", agent), "$[*].tone"))
                .containsExactly("MAINTENANCE");
        assertThat(readAll(get("/api/announcements", admin), "$[?(@.id == '" + read(announced, "$.id") + "')].title"))
                .containsExactly("回線の障害 " + run);
        assertThat(readAll(
                        get("/api/announcements", admin),
                        "$[?(@.id == '" + read(announced, "$.id") + "')].customers[*].id"))
                .containsExactly(organization);
        assertThat(readAll(
                        get("/api/announcements/current?itService=" + itService, alice),
                        "$[?(@.title == '回線の障害 " + run + "')].tone"))
                .containsExactly("MAINTENANCE");
    }

    @Test
    @Requirement(id = "R62-1-5", value = "主管部の責任者は、自部門のサービスの障害や変更の依頼からお知らせを出せる")
    void onlyStewardsAnnounceAndOnlyForAnIncidentOrAChange() {
        String incident = submit("INCIDENT", "回線が切れた");
        String question = submit("SERVICE_REQUEST", "使い方を知りたい");

        assertThat(post("/api/requests/" + question + "/announcements", body("INFO"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/requests/" + incident + "/announcements", body("OUTAGE"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + incident + "/announcements", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get("/api/requests/" + incident + "/announcements", agent), "$[*]"))
                .isEmpty();
        assertThat(readAll(get("/api/announcements", admin), "$[?(@.title == '回線の障害 " + run + "')]"))
                .isEmpty();
        handOnlyTo(itService, List.of("announce.agent@example.com"), admin);
        setDepartmentRole(itService, "announce.agent@example.com", "LEAD");
        assertThat(post("/api/requests/" + incident + "/announcements", body("OUTAGE"), agent))
                .hasStatus(HttpStatus.CREATED);
    }

    private Map<String, Object> body(String tone) {
        Map<String, Object> body = new HashMap<>();
        body.put("itServiceKey", itService);
        body.put("title", "回線の障害 " + run);
        body.put("body", "");
        body.put("tone", tone);
        body.put("startsAt", "2026-12-01T00:00:00Z");
        return body;
    }

    private String submit(String workCategory, String summary) {
        String type = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of(
                                "name",
                                workCategory + " " + summary,
                                "description",
                                "",
                                "workCategory",
                                workCategory,
                                "fields",
                                List.of()),
                        admin),
                "$.id");
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", type, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
