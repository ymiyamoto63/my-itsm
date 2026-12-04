package com.example.backend.platform.project;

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
    private RequestPostProcessor invited;
    private RequestPostProcessor member;
    private RequestPostProcessor outsider;
    private String projectKey = "";
    private String typeId = "";
    private String organizationId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("portalaccess.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("portalaccess.agent@example.com", "担当者", "AGENT");
        invited = signedIn("portalaccess.invited@example.com", "招待 一郎", "CUSTOMER");
        member = signedIn("portalaccess.member@example.com", "組織 花子", "CUSTOMER");
        outsider = signedIn("portalaccess.outsider@example.com", "部外 次郎", "CUSTOMER");
        projectKey = "PA" + RUNS.incrementAndGet();
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "人事の窓口", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/projects/" + projectKey + "/request-types",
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
        organizationId = read(post("/api/organizations", Map.of("name", "人事部 " + projectKey), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + organizationId + "/members",
                        Map.of("email", "portalaccess.member@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void everyCustomerUsesAPortalUntilAnAdminInvitesSome() {
        assertThat(get(accessPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "EVERYONE", "customers": [], "organizations": []}""");
        assertThat(get("/api/projects/" + projectKey, outsider)).hasStatusOk();

        String invitedId = idOf("portalaccess.invited@example.com");
        MvcTestResult saved = put(
                accessPath(),
                Map.of(
                        "access",
                        "INVITED",
                        "customerIds",
                        List.of(invitedId),
                        "organizationIds",
                        List.of(organizationId)),
                admin);

        assertThat(saved).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"access": "INVITED",
                 "customers": [{"id": "%s", "displayName": "招待 一郎", "email": "portalaccess.invited@example.com"}],
                 "organizations": [{"id": "%s", "name": "人事部 %s"}]}""".formatted(
                        invitedId, organizationId, projectKey));
        assertThat(get(accessPath(), admin)).bodyJson().isStrictlyEqualTo(body(saved));

        for (RequestPostProcessor allowed : List.of(invited, member, agent)) {
            assertThat(readAll(get("/api/projects", allowed), "$[*].key")).contains(projectKey);
            assertThat(get("/api/projects/" + projectKey, allowed)).hasStatusOk();
            assertThat(get("/api/projects/" + projectKey + "/request-types", allowed))
                    .hasStatusOk();
        }
        assertThat(submit(invited)).hasStatus(HttpStatus.CREATED);
        assertThat(submit(member)).hasStatus(HttpStatus.CREATED);

        assertThat(readAll(get("/api/projects", outsider), "$[*].key")).doesNotContain(projectKey);
        assertThat(get("/api/projects/" + projectKey, outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/projects/" + projectKey + "/request-types", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/projects/" + projectKey + "/request-types/" + typeId, outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/projects/" + projectKey + "/articles", outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/projects/" + projectKey + "/articles/suggestions?text=休暇", outsider))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(submit(outsider)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(helpCenter(outsider), "$.requestTypes[*].project.key"))
                .doesNotContain(projectKey);
        assertThat(readAll(helpCenter(member), "$.requestTypes[*].project.key")).contains(projectKey);

        MvcTestResult log = get("/api/audit-log?area=PROJECTS", admin);
        assertThat(readAll(
                        log,
                        "$.entries[?(@.action == 'PORTAL_ACCESS_CHANGED' && @.subject == '%s')].changes[*].field"
                                .formatted(projectKey)))
                .containsExactly("portalAccess", "portalCustomers", "portalOrganizations");
        assertThat(readAll(
                        log,
                        "$.entries[?(@.action == 'PORTAL_ACCESS_CHANGED' && @.subject == '%s')].changes[*].after"
                                .formatted(projectKey)))
                .containsExactly("INVITED", "招待 一郎", "人事部 " + projectKey);
    }

    @Test
    void reopeningAPortalLetsEveryoneBackIn() {
        assertThat(put(
                        accessPath(),
                        Map.of("access", "INVITED", "customerIds", List.of(), "organizationIds", List.of()),
                        admin))
                .hasStatusOk();
        assertThat(get("/api/projects/" + projectKey, outsider)).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(put(
                        accessPath(),
                        Map.of("access", "EVERYONE", "customerIds", List.of(), "organizationIds", List.of()),
                        admin))
                .hasStatusOk();

        assertThat(get("/api/projects/" + projectKey, outsider)).hasStatusOk();
        assertThat(submit(outsider)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void onlyCustomersAndExistingOrganizationsCanBeInvited() {
        assertThat(put(
                        accessPath(),
                        Map.of(
                                "access",
                                "INVITED",
                                "customerIds",
                                List.of(idOf("portalaccess.agent@example.com")),
                                "organizationIds",
                                List.of()),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(
                        accessPath(),
                        Map.of(
                                "access",
                                "INVITED",
                                "customerIds",
                                List.of(),
                                "organizationIds",
                                List.of("00000000-0000-0000-0000-000000000000")),
                        admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(accessPath(), admin)).bodyJson().isStrictlyEqualTo("""
                {"access": "EVERYONE", "customers": [], "organizations": []}""");
    }

    @Test
    void onlyAdminsSeeOrChangeWhoMayUseAPortal() {
        Map<String, Object> open = Map.of("access", "EVERYONE", "customerIds", List.of(), "organizationIds", List.of());
        assertThat(get(accessPath(), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(accessPath(), open, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(accessPath(), invited)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/projects/NOPE/portal-access", admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private MvcTestResult helpCenter(RequestPostProcessor as) {
        return mvc.get()
                .uri("/api/help-center/search")
                .param("q", "休暇の相談")
                .with(as)
                .exchange();
    }

    private String accessPath() {
        return "/api/projects/" + projectKey + "/portal-access";
    }

    private MvcTestResult submit(RequestPostProcessor as) {
        return post(
                "/api/projects/" + projectKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "休暇を取りたい", "details", "", "answers", Map.of()),
                as);
    }
}
