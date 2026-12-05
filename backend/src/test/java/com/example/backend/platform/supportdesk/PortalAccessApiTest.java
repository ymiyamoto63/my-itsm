package com.example.backend.platform.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class PortalAccessApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor member;
    private RequestPostProcessor outsider;
    private String supportDeskKey = "";
    private String typeId = "";
    private String organizationId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("portalaccess.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("portalaccess.agent@example.com", "担当者", "AGENT");
        member = signedIn("portalaccess.member@example.com", "組織 花子", "CUSTOMER");
        outsider = signedIn("portalaccess.outsider@example.com", "部外 次郎", "CUSTOMER");
        supportDeskKey = "PA" + RUNS.incrementAndGet();
        assertThat(post(
                        "/api/support-desks",
                        Map.of("key", supportDeskKey, "name", "人事のサポート窓口", "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/support-desks/" + supportDeskKey + "/request-types",
                        Map.of(
                                "name",
                                "休暇の相談",
                                "description",
                                "",
                                "workCategory",
                                "SERVICE_REQUEST",
                                "fields",
                                List.of()),
                        admin),
                "$.id");
        organizationId = read(post("/api/organizations", Map.of("name", "人事部 " + supportDeskKey), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + organizationId + "/members",
                        Map.of("email", "portalaccess.member@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void everyCustomerUsesAPortalUntilAnAdminLimitsItToContracts() {
        assertThat(get(accessPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "EVERYONE"}""");
        assertThat(get("/api/support-desks/" + supportDeskKey, outsider)).hasStatusOk();

        MvcTestResult saved = put(accessPath(), Map.of("access", "CONTRACTED"), admin);
        String service = read(
                post(
                        "/api/services",
                        Map.of(
                                "name",
                                "人事 " + supportDeskKey,
                                "description",
                                "",
                                "tier",
                                "TIER_3",
                                "supportDesk",
                                supportDeskKey),
                        admin),
                "$.id");
        assertThat(post(
                        "/api/contracts",
                        Map.of("serviceId", service, "organizationId", organizationId, "startsOn", "2000-01-01"),
                        admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"access": "CONTRACTED"}""");
        assertThat(get(accessPath(), admin)).bodyJson().isStrictlyEqualTo(body(saved));

        for (RequestPostProcessor allowed : List.of(member, agent)) {
            assertThat(readAll(get("/api/support-desks", allowed), "$[*].key")).contains(supportDeskKey);
            assertThat(get("/api/support-desks/" + supportDeskKey, allowed)).hasStatusOk();
            assertThat(get("/api/support-desks/" + supportDeskKey + "/request-types", allowed))
                    .hasStatusOk();
        }
        assertThat(submit(member)).hasStatus(HttpStatus.CREATED);

        assertThat(readAll(get("/api/support-desks", outsider), "$[*].key")).doesNotContain(supportDeskKey);
        assertThat(get("/api/support-desks/" + supportDeskKey, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/support-desks/" + supportDeskKey + "/request-types", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/support-desks/" + supportDeskKey + "/request-types/" + typeId, outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/support-desks/" + supportDeskKey + "/articles", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/support-desks/" + supportDeskKey + "/articles/suggestions?text=休暇", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(helpCenter(outsider), "$.requestTypes[*].supportDesk.key"))
                .doesNotContain(supportDeskKey);
        assertThat(readAll(helpCenter(member), "$.requestTypes[*].supportDesk.key"))
                .contains(supportDeskKey);

        MvcTestResult log = get("/api/audit-log?area=SUPPORT_DESKS", admin);
        assertThat(readAll(
                        log,
                        "$.entries[?(@.action == 'PORTAL_ACCESS_CHANGED' && @.subject == '%s')].changes[*].field"
                                .formatted(supportDeskKey)))
                .containsExactly("portalAccess");
        assertThat(readAll(
                        log,
                        "$.entries[?(@.action == 'PORTAL_ACCESS_CHANGED' && @.subject == '%s')].changes[*].after"
                                .formatted(supportDeskKey)))
                .containsExactly("CONTRACTED");
    }

    @Test
    void reopeningAPortalLetsEveryoneBackIn() {
        assertThat(put(accessPath(), Map.of("access", "CONTRACTED"), admin)).hasStatusOk();
        assertThat(get("/api/support-desks/" + supportDeskKey, outsider)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(put(accessPath(), Map.of("access", "EVERYONE"), admin)).hasStatusOk();

        assertThat(get("/api/support-desks/" + supportDeskKey, outsider)).hasStatusOk();
        assertThat(submit(outsider)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void anUnknownAccessIsRejected() {
        assertThat(put(accessPath(), Map.of("access", "INVITED"), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(accessPath(), Map.of(), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(accessPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "EVERYONE"}""");
    }

    @Test
    void onlyAdminsSeeOrChangeWhoMayUseAPortal() {
        Map<String, Object> open = Map.of("access", "EVERYONE");
        assertThat(get(accessPath(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(accessPath(), open, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(accessPath(), member)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/support-desks/NOPE/portal-access", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private MvcTestResult helpCenter(RequestPostProcessor as) {
        return mvc.get()
                .uri("/api/help-center/search")
                .param("q", "休暇の相談")
                .with(as)
                .exchange();
    }

    private String accessPath() {
        return "/api/support-desks/" + supportDeskKey + "/portal-access";
    }

    private MvcTestResult submit(RequestPostProcessor as) {
        return post(
                "/api/support-desks/" + supportDeskKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "休暇を取りたい", "details", "", "answers", Map.of()),
                as);
    }
}
