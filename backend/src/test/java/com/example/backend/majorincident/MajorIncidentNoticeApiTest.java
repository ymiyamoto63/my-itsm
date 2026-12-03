package com.example.backend.majorincident;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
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

class MajorIncidentNoticeApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor declarer;
    private RequestPostProcessor alice;
    private String run = "";
    private String project = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        run = String.valueOf(RUNS.incrementAndGet());
        admin = signedIn(email("admin"), "管理者", "ADMIN");
        declarer = signedIn(email("declarer"), "宣言する人", "AGENT");
        alice = signedIn(email("alice"), "アリス", "CUSTOMER");
        project = "MV" + run;
        assertThat(post("/api/projects", Map.of("key", project, "name", "通知 " + project, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/projects/" + project + "/request-types",
                        Map.of("name", "障害", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    void declaringTellsTheAssigneeAndTheOwnersOfTheAffectedServices() {
        signedIn(email("owner"), "メールの責任者", "AGENT");
        signedIn(email("assignee"), "担当者", "AGENT");
        signedIn(email("bystander"), "関係ない人", "AGENT");
        String mail = service("メール " + project, email("owner"));
        String vpn = service("VPN " + project, email("declarer"));
        String key = submit("全社でメールが止まった");
        assertThat(put("/api/requests/" + key + "/services", Map.of("serviceIds", List.of(mail, vpn)), declarer))
                .hasStatusOk();
        assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", idOf(email("assignee"))), admin))
                .hasStatusOk();

        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), declarer))
                .hasStatusOk();

        for (String who : List.of("owner", "assignee")) {
            List<ReceivedMail> received = notices(email(who));
            assertThat(received).hasSize(1);
            assertThat(received.getFirst().subject()).isEqualTo("[重大インシデント] " + key + " 全社でメールが止まった");
            assertThat(received.getFirst().text())
                    .contains("宣言する人さんが " + key + "「全社でメールが止まった」を重大インシデントと宣言しました。")
                    .contains("影響するサービス: VPN " + project + "、メール " + project)
                    .contains("/queue/" + key);
        }
        assertThat(notices(email("declarer"))).isEmpty();
        assertThat(notices(email("bystander"))).isEmpty();
        assertThat(notices(email("admin"))).isEmpty();
        assertThat(notices(email("alice"))).isEmpty();
    }

    @Test
    void ownersWhoCannotSeeTheRequestAreNotTold() {
        signedIn(email("closed"), "扱わない人", "AGENT");
        signedIn(email("elsewhere"), "別のサービスアカウントの人", "AGENT");
        String closed = service("勤怠 " + project, email("closed"));
        String elsewhere = service("経費 " + project, email("elsewhere"));
        signedIn(email("owner"), "見える責任者", "AGENT");
        String visible = service("交通費 " + project, email("owner"));
        handOnlyTo(project, List.of(email("declarer"), email("elsewhere"), email("owner")), admin);
        var _ = serviceAccountOnlyFor("別の拠点 " + project, List.of(email("elsewhere")), admin);
        String key = submit("勤怠と経費が開けない");
        assertThat(put(
                        "/api/requests/" + key + "/services",
                        Map.of("serviceIds", List.of(closed, elsewhere, visible)),
                        declarer))
                .hasStatusOk();

        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), declarer))
                .hasStatusOk();

        assertThat(notices(email("owner")))
                .singleElement()
                .extracting(ReceivedMail::text)
                .asString()
                .contains("影響するサービス: 交通費 " + project + "、勤怠 " + project + "、経費 " + project);
        assertThat(notices(email("closed"))).isEmpty();
        assertThat(notices(email("elsewhere"))).isEmpty();
    }

    @Test
    void anIncidentWithoutServicesSaysSo() {
        signedIn(email("assignee"), "担当者", "AGENT");
        String key = submit("何かが遅い");
        assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", idOf(email("assignee"))), admin))
                .hasStatusOk();

        assertThat(put("/api/requests/" + key + "/major-incident", Map.of(), declarer))
                .hasStatusOk();

        assertThat(notices(email("assignee")))
                .singleElement()
                .extracting(ReceivedMail::text)
                .asString()
                .contains("影響するサービスはまだ結び付けられていません。");
    }

    private List<ReceivedMail> notices(String to) {
        return mailpit.receivedBy(to).stream()
                .filter(mail -> mail.subject().startsWith("[重大インシデント]"))
                .toList();
    }

    private String email(String who) {
        return "notice" + run + "." + who + "@example.com";
    }

    private String service(String name, String ownerEmail) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("name", name);
        body.put("description", "");
        body.put("tier", "TIER_1");
        body.put("ownerId", idOf(ownerEmail));
        MvcTestResult created = post("/api/services", body, admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/projects/" + project + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
