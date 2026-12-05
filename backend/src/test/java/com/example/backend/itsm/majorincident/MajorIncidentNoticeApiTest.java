package com.example.backend.itsm.majorincident;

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
    private String supportDesk = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        run = String.valueOf(RUNS.incrementAndGet());
        admin = signedIn(email("admin"), "管理者", "ADMIN");
        declarer = signedIn(email("declarer"), "宣言する人", "AGENT");
        alice = signedIn(email("alice"), "アリス", "CUSTOMER");
        supportDesk = "MV" + run;
        assertThat(post(
                        "/api/support-desks",
                        Map.of("key", supportDesk, "name", "通知 " + supportDesk, "description", ""),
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
    void declaringTellsTheAssigneeAndTheOwnersOfTheAffectedServices() {
        signedIn(email("owner"), "メールの責任者", "AGENT");
        signedIn(email("assignee"), "担当者", "AGENT");
        signedIn(email("bystander"), "関係ない人", "AGENT");
        handOnlyTo(
                supportDesk, List.of(email("declarer"), email("owner"), email("assignee"), email("bystander")), admin);
        setDepartmentRole(supportDesk, email("owner"), "LEAD");
        setDepartmentRole(supportDesk, email("declarer"), "LEAD");
        String mail = service("メール " + supportDesk, supportDesk);
        String vpn = service("VPN " + supportDesk, supportDesk);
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
                    .contains("影響するサービス: VPN " + supportDesk + "、メール " + supportDesk)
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
        String other = "MW" + run;
        assertThat(post("/api/support-desks", Map.of("key", other, "name", "別 " + other, "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        handOnlyTo(other, List.of(email("closed")), admin);
        setDepartmentRole(other, email("closed"), "LEAD");
        String closed = service("勤怠 " + supportDesk, other);
        String elsewhere = service("経費 " + supportDesk, other);
        signedIn(email("owner"), "見える責任者", "AGENT");
        handOnlyTo(supportDesk, List.of(email("declarer"), email("owner")), admin);
        setDepartmentRole(supportDesk, email("owner"), "LEAD");
        String visible = service("交通費 " + supportDesk, supportDesk);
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
                .contains("影響するサービス: 交通費 " + supportDesk + "、勤怠 " + supportDesk + "、経費 " + supportDesk);
        assertThat(notices(email("closed"))).isEmpty();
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

    private String service(String name, String handledBy) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("name", name);
        body.put("description", "");
        body.put("tier", "TIER_1");
        body.put("supportDesk", handledBy);
        MvcTestResult created = post("/api/services", body, admin);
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
