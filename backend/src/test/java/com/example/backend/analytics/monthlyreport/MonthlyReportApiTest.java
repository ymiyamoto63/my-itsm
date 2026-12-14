package com.example.backend.analytics.monthlyreport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.analytics.monthlyreport.application.MonthlyReportClock;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class MonthlyReportApiTest extends ApiTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    @Autowired
    private MonthlyReportClock monthlyReports;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private String run = "";
    private String aliceEmail = "";
    private String carolEmail = "";
    private String outsiderEmail = "";
    private String itServiceKey = "";
    private String organization = "";
    private String company = "";
    private String companyName = "";

    @BeforeEach
    void setUp() {
        run = UUID.randomUUID().toString().substring(0, 8);
        admin = signedIn("monthly-report.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("monthly-report.agent@example.com", "担当者", "AGENT");
        aliceEmail = "monthly-report." + run + ".alice@example.com";
        carolEmail = "monthly-report." + run + ".carol@example.com";
        outsiderEmail = "monthly-report." + run + ".outsider@example.com";
        signedIn(aliceEmail, "アリス", "CUSTOMER");
        signedIn(carolEmail, "キャロル", "CUSTOMER");
        signedIn(outsiderEmail, "部外者", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post(
                        "/api/services",
                        Map.of("key", itServiceKey, "name", "回線 " + itServiceKey, "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        organization = read(post("/api/organizations", Map.of("name", "月次の拠点 " + run), admin), "$.id");
        for (String email : List.of(aliceEmail, carolEmail)) {
            assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", email), admin))
                    .hasStatus(HttpStatus.CREATED);
        }
        company = jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                .param("id", organization)
                .query(String.class)
                .single();
        companyName = jdbc.sql("SELECT name FROM customer_companies WHERE id = :id::uuid")
                .param("id", company)
                .query(String.class)
                .single();
        openPortalOnlyTo(itServiceKey, List.of(), List.of(organization), admin);
    }

    @Test
    @Requirement(id = "R69-0-285", value = "管理者は顧客企業ごとに、月次の報告を送る日と宛先のお客様を決め、止められ、変更は監査ログに残る")
    void anAdminChoosesTheDayAndTheRecipientsAmongTheCustomersOfTheCompany() {
        MvcTestResult empty = get(uri(), admin);
        assertThat(empty).hasStatusOk().bodyJson().extractingPath("$.schedule").isNull();
        assertThat(readAll(empty, "$.candidates[*].displayName")).containsExactly("アリス", "キャロル");

        MvcTestResult saved = put(uri(), schedule(5, idOf(aliceEmail)), admin);

        assertThat(saved).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"sendDay": 5, "recipients": [{"displayName": "アリス"}]}
                """);
        assertThat(get(uri(), admin)).bodyJson().isLenientlyEqualTo("""
                {"schedule": {"sendDay": 5, "recipients": [{"displayName": "アリス"}]}}
                """);
        LocalDate today = LocalDate.now(TOKYO);
        YearMonth firstMonth = YearMonth.from(today).minusMonths(today.getDayOfMonth() >= 5 ? 0 : 1);
        assertThat(sentThrough()).isEqualTo(firstMonth.minusMonths(1).atDay(1));

        assertThat(put(
                        uri(),
                        Map.of("sendDay", 28, "recipientIds", List.of(idOf(aliceEmail), idOf(carolEmail))),
                        admin))
                .hasStatusOk();
        assertThat(put(uri(), schedule(28, idOf(carolEmail)), admin)).hasStatusOk();
        assertThat(sentThrough()).isEqualTo(firstMonth.minusMonths(1).atDay(1));
        assertThat(delete(uri(), admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(uri(), admin)).bodyJson().extractingPath("$.schedule").isNull();
        assertThat(delete(uri(), admin)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(JsonPath.<List<Map<String, String>>>read(
                        body(get("/api/audit-log?area=USERS", admin)),
                        "$.entries[?(@.subject == '" + companyName
                                + "' && @.action == 'MONTHLY_REPORT_CHANGED')].changes[*]"))
                .containsExactly(
                        Map.of("field", "sendDay", "before", "28", "after", ""),
                        Map.of("field", "reportRecipients", "before", "キャロル", "after", ""),
                        Map.of("field", "reportRecipients", "before", "アリス、キャロル", "after", "キャロル"),
                        Map.of("field", "sendDay", "before", "5", "after", "28"),
                        Map.of("field", "reportRecipients", "before", "アリス", "after", "アリス、キャロル"),
                        Map.of("field", "sendDay", "before", "", "after", "5"),
                        Map.of("field", "reportRecipients", "before", "", "after", "アリス"));
    }

    @Test
    @Requirement(id = "R69-0-286", value = "月次の報告を決められるのは管理者だけで、送る日は 1〜28 日、宛先はその顧客企業の止められていないお客様 1〜20 人")
    void onlyAdminsChooseADayFromOneToTwentyEightAndActiveCustomersOfTheCompany() {
        String alice = idOf(aliceEmail);
        assertThat(get(uri(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(uri(), schedule(5, alice), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(uri(), schedule(0, alice), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri(), schedule(29, alice), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri(), schedule(1, alice), admin)).hasStatusOk();
        assertThat(put(uri(), schedule(28, alice), admin)).hasStatusOk();
        assertThat(put(uri(), Map.of("sendDay", 5, "recipientIds", List.of()), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        List<String> twenty = new ArrayList<>(List.of(alice, idOf(carolEmail)));
        for (int number = 3; number <= 21; number++) {
            String email = "monthly-report." + run + ".customer" + number + "@example.com";
            signedIn(email, "お客様 " + number, "CUSTOMER");
            assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", email), admin))
                    .hasStatus(HttpStatus.CREATED);
            twenty.add(idOf(email));
        }
        String twentyFirst = twenty.removeLast();
        assertThat(put(uri(), Map.of("sendDay", 5, "recipientIds", twenty), admin))
                .hasStatusOk();
        twenty.add(twentyFirst);
        assertThat(put(uri(), Map.of("sendDay", 5, "recipientIds", twenty), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri(), schedule(5, idOf(outsiderEmail)), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri(), schedule(5, idOf("monthly-report.agent@example.com")), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/customer-companies/" + UUID.randomUUID() + "/monthly-report", admin))
                .hasStatus(HttpStatus.NOT_FOUND);

        deactivate(carolEmail);
        assertThat(readAll(get(uri(), admin), "$.candidates[*].displayName"))
                .contains("アリス")
                .doesNotContain("キャロル");
        assertThat(put(uri(), schedule(5, idOf(carolEmail)), admin)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-287", value = "送る日が来ると、前の月の契約ごとの依頼・SLA・稼働率を宛先のお客様に 1 度だけメールで送り、止められた人には送らない")
    void theClockSendsTheLastMonthOnceToEachActiveRecipient() {
        assertThat(put(uri(), Map.of("sendDay", 1, "recipientIds", List.of(idOf(aliceEmail), idOf(carolEmail))), admin))
                .hasStatusOk();
        deactivate(carolEmail);
        jdbc.sql("UPDATE monthly_reports SET sent_through = DATE '2000-01-01' WHERE company_id = :id::uuid")
                .param("id", company)
                .update();

        monthlyReports.tick();
        monthlyReports.tick();

        YearMonth lastMonth = YearMonth.now(TOKYO).minusMonths(1);
        List<ReceivedMail> mails = mailpit.receivedBy(aliceEmail);
        assertThat(mails).singleElement().satisfies(mail -> {
            assertThat(mail.subject())
                    .isEqualTo("[月次の報告] " + companyName + " 様 " + lastMonth.getYear() + " 年 "
                            + lastMonth.getMonthValue() + " 月");
            assertThat(mail.text()).contains("回線 " + itServiceKey, "受け付けた依頼: 0 件", "my-report?month=" + lastMonth);
        });
        assertThat(mailpit.receivedBy(carolEmail)).isEmpty();
        assertThat(sentThrough()).isEqualTo(lastMonth.atDay(1));
    }

    private void deactivate(String email) {
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", email)
                .update();
    }

    private LocalDate sentThrough() {
        return jdbc.sql("SELECT sent_through FROM monthly_reports WHERE company_id = :id::uuid")
                .param("id", company)
                .query(LocalDate.class)
                .single();
    }

    private String uri() {
        return "/api/customer-companies/" + company + "/monthly-report";
    }

    private static Map<String, Object> schedule(int day, String recipient) {
        return Map.of("sendDay", day, "recipientIds", List.of(recipient));
    }
}
