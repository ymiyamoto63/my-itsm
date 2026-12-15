package com.example.backend.servicedesk.delegation;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ApprovalDelegationApiTest extends ApiTest {

    private static final String DELEGATE = "/api/account/approval-delegate";
    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor lead;
    private RequestPostProcessor colleague;
    private RequestPostProcessor deputy;
    private RequestPostProcessor reporter;
    private String leadEmail = "";
    private String colleagueEmail = "";
    private String deputyEmail = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        leadEmail = "delegation" + run + ".lead@example.com";
        colleagueEmail = "delegation" + run + ".colleague@example.com";
        deputyEmail = "delegation" + run + ".deputy@example.com";
        RequestPostProcessor admin = signedIn("delegation.admin@example.com", "管理者", "ADMIN");
        lead = signedIn(leadEmail, "部長", "AGENT");
        colleague = signedIn(colleagueEmail, "課長", "AGENT");
        deputy = signedIn(deputyEmail, "代理", "AGENT");
        reporter = signedIn("delegation.reporter@example.com", "アリス", "CUSTOMER");
        itServiceKey = "DG" + run;
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "代理", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "購入", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        assertThat(askForApprovalOnArrival(itServiceKey, List.of(leadEmail, colleagueEmail), "EVERY_REQUEST", 2, admin))
                .isEqualTo(200);
    }

    @Test
    @Requirement(id = "R69-0-42", value = "スタッフは承認をほかのスタッフに任せられ、代理人には承認の依頼がメールで届き、代わりに決めた記録には誰の代理かが残る")
    void aDeputyApprovesInPlaceOfTheAbsentApprover() {
        assertThat(get(DELEGATE, lead)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"delegate": null}
                """);
        assertThat(put(DELEGATE, Map.of("email", " " + deputyEmail.toUpperCase(java.util.Locale.ROOT)), lead))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.delegate.displayName")
                .isEqualTo("代理");

        String key = read(submit(), "$.key");

        assertThat(mailpit.receivedBy(deputyEmail))
                .extracting(ReceivedMail::text)
                .singleElement()
                .asString()
                .contains("部長 さんの代理として、アリス さんの依頼「モニターを買いたい」の承認をお願いします。");
        assertThat(mailpit.receivedBy(leadEmail)).hasSize(1);
        assertThat(readAll(get("/api/approvals", deputy), "$[*].key")).containsExactly(key);
        MvcTestResult seen = get("/api/requests/" + key, deputy);
        assertThat(seen).bodyJson().extractingPath("$.approval.awaitsYou").isEqualTo(true);
        assertThat(readAll(seen, "$.approval.delegations[*].delegate.displayName"))
                .containsExactly("代理");
        assertThat(readAll(seen, "$.approval.delegations[*].approverId")).containsExactly(idOf(leadEmail));

        MvcTestResult approved = decide(key, "APPROVED", deputy);

        assertThat(approved).hasStatusOk();
        assertThat(readAll(approved, "$.approval.approvedBy[*].displayName")).containsExactly("部長");
        assertThat(approved).bodyJson().extractingPath("$.approval.awaitsYou").isEqualTo(false);
        assertThat(readAll(get("/api/approvals", deputy), "$[*].key")).isEmpty();
        assertThat(readAll(get("/api/approvals", lead), "$[*].key")).isEmpty();
        assertThat(decide(key, "APPROVED", lead)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(read(get("/api/requests/" + key + "/activity", lead), "$[0].actor.displayName"))
                .isEqualTo("代理");
        assertThat(delete(DELEGATE, lead)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", lead),
                        "$[?(@.change.type == 'APPROVAL_DECIDED')].change.onBehalfOf.displayName"))
                .containsExactly("部長");

        assertThat(decide(key, "APPROVED", colleague))
                .bodyJson()
                .extractingPath("$.status.name")
                .isEqualTo("対応中");
    }

    @Test
    @Requirement(id = "R69-0-43", value = "承認の代理は本人が解除するまで続き、解除すると代理人はその承認を決められない")
    void theDelegationEndsWhenTheApproverClearsIt() {
        assertThat(put(DELEGATE, Map.of("email", deputyEmail), lead)).hasStatusOk();
        String key = read(submit(), "$.key");
        assertThat(readAll(get("/api/approvals", deputy), "$[*].key")).containsExactly(key);

        assertThat(delete(DELEGATE, lead)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get(DELEGATE, lead)).bodyJson().extractingPath("$.delegate").isNull();
        assertThat(readAll(get("/api/approvals", deputy), "$[*].key")).isEmpty();
        assertThat(readAll(get("/api/requests/" + key, deputy), "$.approval.delegations[*]"))
                .isEmpty();
        assertThat(decide(key, "APPROVED", deputy)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(DELEGATE, lead)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R69-0-44", value = "代理人がスタッフでなくなるか止められると、承認の代理は効かなくなる")
    void aDeputyWhoLeftTheStaffOrWasDeactivatedNoLongerApproves() {
        assertThat(put(DELEGATE, Map.of("email", deputyEmail), lead)).hasStatusOk();
        String key = read(submit(), "$.key");
        assertThat(readAll(get("/api/approvals", deputy), "$[*].key")).containsExactly(key);

        jdbc.sql("UPDATE users SET role = 'CUSTOMER' WHERE email = :email")
                .param("email", deputyEmail)
                .update();
        RequestPostProcessor customer = signedIn(deputyEmail, "代理", "CUSTOMER");

        assertThat(get(DELEGATE, lead)).bodyJson().extractingPath("$.delegate").isNull();
        assertThat(readAll(get("/api/requests/" + key, lead), "$.approval.delegations[*]"))
                .isEmpty();
        assertThat(readAll(get("/api/approvals", customer), "$[*].key")).isEmpty();

        jdbc.sql("UPDATE users SET role = 'AGENT', deactivated_at = now() WHERE email = :email")
                .param("email", deputyEmail)
                .update();
        assertThat(get(DELEGATE, lead)).bodyJson().extractingPath("$.delegate").isNull();
        assertThat(readAll(get("/api/requests/" + key, lead), "$.approval.delegations[*]"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-45", value = "代理人の決定は承認者 1 人分の票として数え、本人が決めた分や代理人自身の分を重ねて数えない")
    void aDeputyDoesNotApproveTwiceForAnApproverWhoAlreadyDecided() {
        assertThat(put(DELEGATE, Map.of("email", colleagueEmail), lead)).hasStatusOk();
        String key = read(submit(), "$.key");

        assertThat(decide(key, "APPROVED", lead)).hasStatusOk();
        assertThat(get("/api/requests/" + key, colleague))
                .bodyJson()
                .extractingPath("$.approval.awaitsYou")
                .isEqualTo(true);
        assertThat(decide(key, "APPROVED", colleague))
                .bodyJson()
                .extractingPath("$.status.name")
                .isEqualTo("対応中");
    }

    @Test
    @Requirement(id = "R69-0-45")
    void anApproverWhoIsAlsoTheDeputyCastsOnlyOneVote() {
        assertThat(put(DELEGATE, Map.of("email", colleagueEmail), lead)).hasStatusOk();
        String key = read(submit(), "$.key");

        assertThat(decide(key, "APPROVED", colleague)).hasStatusOk();

        assertThat(decide(key, "APPROVED", colleague)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + key, colleague))
                .bodyJson()
                .extractingPath("$.approval.awaitsYou")
                .isEqualTo(false);
        assertThat(readAll(get("/api/approvals", colleague), "$[*].key")).isEmpty();
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", lead),
                        "$[?(@.change.type == 'APPROVAL_DECIDED')].change.onBehalfOf"))
                .singleElement()
                .isNull();
        assertThat(decide(key, "APPROVED", lead))
                .bodyJson()
                .extractingPath("$.status.name")
                .isEqualTo("対応中");
    }

    @Test
    @Requirement(id = "R69-0-46", value = "承認を任せられるのは自分以外の有効なスタッフだけで、お客様は承認の代理を決められない")
    void onlyStaffDelegateToAnotherActiveStaffMember() {
        assertThat(put(DELEGATE, Map.of("email", leadEmail), lead)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(DELEGATE, Map.of("email", "delegation.reporter@example.com"), lead))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(DELEGATE, Map.of("email", "nobody@example.com"), lead)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(DELEGATE, Map.of("email", "not-an-email"), lead)).hasStatus(HttpStatus.BAD_REQUEST);
        jdbc.sql("UPDATE users SET deactivated_at = now() WHERE email = :email")
                .param("email", deputyEmail)
                .update();
        assertThat(put(DELEGATE, Map.of("email", deputyEmail), lead)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(DELEGATE, lead)).bodyJson().extractingPath("$.delegate").isNull();

        assertThat(get(DELEGATE, reporter)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(DELEGATE, Map.of("email", leadEmail), reporter)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete(DELEGATE, reporter)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(DELEGATE, anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "モニターを買いたい", "details", "", "answers", Map.of()),
                reporter);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return created;
    }

    private MvcTestResult decide(String key, String decision, RequestPostProcessor as) {
        return post("/api/requests/" + key + "/approval", Map.of("decision", decision), as);
    }
}
