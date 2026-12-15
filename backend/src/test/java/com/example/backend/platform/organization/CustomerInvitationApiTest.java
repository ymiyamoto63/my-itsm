package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class CustomerInvitationApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor lead;
    private RequestPostProcessor member;
    private RequestPostProcessor alice;
    private String stamp = "";
    private String run = "";
    private String tokyo = "";
    private String osaka = "";
    private String elsewhere = "";
    private String ended = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "-" + System.nanoTime();
        stamp = "招待" + run;
        admin = signedIn("invite.admin@example.com", "管理者", "ADMIN");
        String leadEmail = "invite" + run + ".lead@example.com";
        String memberEmail = "invite" + run + ".member@example.com";
        lead = signedIn(leadEmail, "招待の責任者", "AGENT");
        member = signedIn(memberEmail, "招待の社員", "AGENT");
        alice = signedIn("invite" + run + ".alice@example.com", "アリス", "CUSTOMER");
        String company = read(post("/api/customer-companies", Map.of("name", stamp + " 商事"), admin), "$.id");
        tokyo = organization(stamp + " 東京", company);
        osaka = organization(stamp + " 大阪", company);
        String otherCompany = read(post("/api/customer-companies", Map.of("name", stamp + " 工業"), admin), "$.id");
        elsewhere = organization(stamp + " 工業 本社", otherCompany);
        String endedCompany = read(post("/api/customer-companies", Map.of("name", stamp + " 物産"), admin), "$.id");
        ended = organization(stamp + " 物産 本社", endedCompany);
        String own = createService(stamp + " 回線", "TIER_2", admin);
        String other = createService(stamp + " 基盤", "TIER_2", admin);
        handOnlyTo(itServiceKeyOf(own), List.of(leadEmail, memberEmail), admin);
        setDepartmentRole(itServiceKeyOf(own), leadEmail, "LEAD");
        contract(own, "companyId", company, null);
        contract(other, "companyId", otherCompany, null);
        contract(own, "companyId", endedCompany, "2020-03-31");
    }

    @Test
    @Requirement(id = "R62-3-1", value = "主管部の責任者は、自部門のサービスを契約している顧客企業の組織にお客様を招待し、招待のメールが届く")
    void aLeadInvitesCustomersIntoOrganizationsThatContractTheOwnService() {
        assertThat(readAll(get("/api/organizations/invitable", lead), "$[*].name"))
                .containsExactly(stamp + " 大阪", stamp + " 東京");
        assertThat(readAll(get("/api/organizations/invitable", lead), "$[*].companyName"))
                .containsOnly(stamp + " 商事");

        String email = "invite" + run + ".bob@example.com";
        assertThat(post("/api/organizations/" + tokyo + "/invitations", invitation(email, "ボブ"), lead))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.invited")
                .isEqualTo(true);
        assertThat(readAll(get("/api/organizations/" + tokyo + "/members", admin), "$[*].email"))
                .containsExactly(email);
        assertThat(mailpit.receivedBy(email)).hasSize(1);
        assertThat(readAll(get("/api/users?q=" + email, admin), "$[?(@.email == '" + email + "')].role"))
                .containsExactly("CUSTOMER");

        String aliceEmail = "invite" + run + ".alice@example.com";
        assertThat(post("/api/organizations/" + osaka + "/invitations", invitation(aliceEmail, "アリス"), lead))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.invited")
                .isEqualTo(false);
        assertThat(readAll(get("/api/organizations/" + osaka + "/members", admin), "$[*].email"))
                .containsExactly(aliceEmail);
        assertThat(mailpit.receivedBy(aliceEmail)).isEmpty();
        assertThat(readAll(
                        get("/api/audit-log?area=USERS", admin),
                        "$.entries[?(@.subject == '" + stamp + " 東京')].actor.displayName"))
                .contains("招待の責任者");
    }

    @Test
    @Requirement(id = "R62-3-2", value = "責任者は、自部門のサービスを契約していない組織と、契約が終わった組織にはお客様を招待できない")
    void aLeadDoesNotInviteIntoOtherOrganizations() {
        for (String organization : List.of(elsewhere, ended)) {
            assertThat(post(
                            "/api/organizations/" + organization + "/invitations",
                            invitation("invite" + run + ".carol@example.com", "キャロル"),
                            lead))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }
        assertThat(readAll(get("/api/organizations/invitable", lead), "$[*].id"))
                .doesNotContain(elsewhere, ended);
        assertThat(readAll(get("/api/organizations/invitable", admin), "$[*].id"))
                .contains(tokyo, osaka, elsewhere, ended);
    }

    @Test
    @Requirement(id = "R62-3-3", value = "責任者でない社員とお客様は招待できず、スタッフのアドレスはお客様として招待できない")
    void otherPeopleDoNotInviteAndStaffAreNotInvitedAsCustomers() {
        assertThat(readAll(get("/api/organizations/invitable", member), "$[*]")).isEmpty();
        assertThat(post(
                        "/api/organizations/" + tokyo + "/invitations",
                        invitation("invite" + run + ".dave@example.com", "デイブ"),
                        member))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/organizations/invitable", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post(
                        "/api/organizations/" + tokyo + "/invitations",
                        invitation("invite" + run + ".member@example.com", "社員"),
                        lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/organizations/" + tokyo + "/invitations", invitation("x", "名前"), lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-199", value = "責任者は、ほかの顧客企業の組織にいるお客様を自部門の契約先の組織に招待できず、管理者はできる")
    void aLeadDoesNotPullACustomerOfAnotherCompanyIntoTheirContractor() {
        String carolEmail = "invite" + run + ".carol@example.com";
        signedIn(carolEmail, "キャロル", "CUSTOMER");
        assertThat(post("/api/organizations/" + elsewhere + "/members", Map.of("email", carolEmail), admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(post("/api/organizations/" + tokyo + "/invitations", invitation(carolEmail, "キャロル"), lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(readAll(get("/api/organizations/" + tokyo + "/members", admin), "$[*].email"))
                .doesNotContain(carolEmail);
        assertThat(post("/api/organizations/" + tokyo + "/invitations", invitation(carolEmail, "キャロル"), admin))
                .hasStatusOk();

        String aliceEmail = "invite" + run + ".alice@example.com";
        assertThat(post("/api/organizations/" + tokyo + "/invitations", invitation(aliceEmail, "アリス"), lead))
                .hasStatusOk();
        assertThat(post("/api/organizations/" + osaka + "/invitations", invitation(aliceEmail, "アリス"), lead))
                .hasStatusOk();
    }

    private String organization(String name, String company) {
        return read(post("/api/organizations", Map.of("name", name, "companyId", company), admin), "$.id");
    }

    private void contract(String service, String partyField, String party, @Nullable String endsOn) {
        Map<String, Object> body = new HashMap<>();
        body.put("serviceId", service);
        body.put(partyField, party);
        body.put("startsOn", "2020-01-01");
        if (endsOn != null) {
            body.put("endsOn", endsOn);
        }
        assertThat(post("/api/contracts", body, admin)).hasStatus(HttpStatus.CREATED);
    }

    private static Map<String, String> invitation(String email, String displayName) {
        return Map.of("email", email, "displayName", displayName);
    }
}
