package com.example.backend.platform.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class OrganizationApiTest extends ApiTest {

    private static final AtomicInteger NAMES = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String name = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("org.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("org.agent@example.com", "担当者", "AGENT");
        alice = signedIn("org.alice@example.com", "アリス", "CUSTOMER");
        name = "経理部 " + NAMES.incrementAndGet();
    }

    @Test
    @Requirement(id = "R69-0-191", value = "管理者は組織を作り、名前を変え、消せる")
    void adminManagesOrganizations() {
        MvcTestResult created = create(" " + name + " ");
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String id = read(created, "$.id");
        assertThat(created).bodyJson().extractingPath("$.name").isEqualTo(name);
        assertThat(created.getResponse().getHeader("Location")).isEqualTo("/api/organizations/" + id);
        assertThat(names()).contains(name);

        MvcTestResult renamed = put("/api/organizations/" + id, Map.of("name", name + " (本社)"), admin);
        assertThat(renamed).hasStatusOk().bodyJson().extractingPath("$.name").isEqualTo(name + " (本社)");
        assertThat(names()).contains(name + " (本社)").doesNotContain(name);

        assertThat(delete("/api/organizations/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(names()).doesNotContain(name + " (本社)");
        assertThat(delete("/api/organizations/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/organizations/" + id, Map.of("name", "x"), admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R69-0-193", value = "組織と顧客企業の名前は 1〜100 文字で、大文字と小文字を区別せずに重ならない")
    void namesAreRequiredAndUniqueIgnoringCase() {
        String id = read(create(name), "$.id");
        String other = read(create(name + " 別"), "$.id");

        assertThat(create(name.toUpperCase(Locale.ROOT))).hasStatus(HttpStatus.CONFLICT);
        assertThat(put("/api/organizations/" + other, Map.of("name", name), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(create("  ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(create("あ".repeat(101))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/organizations/" + id, Map.of("name", name), admin)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-194", value = "組織と顧客企業を扱えるのは管理者だけで、エージェントは組織の一覧だけを見られ、お客様は見られない")
    void onlyAdminsManageOrganizationsAndStaffListThem() {
        String id = read(create(name), "$.id");
        assertThat(post(
                        "/api/services",
                        Map.of("key", uniqueItServiceKey(), "name", "誰でも使える " + name, "description", ""),
                        admin))
                .hasStatus(HttpStatus.CREATED);

        assertThat(get("/api/organizations", alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(readAll(get("/api/organizations", agent), "$[*].id")).contains(id);
        assertThat(post("/api/organizations", Map.of("name", "x"), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/organizations/" + id + "/members", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(addMember(id, "org.alice@example.com", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-192", value = "管理者は登録済みのお客様だけを組織に足し外しでき、お客様は自分の組織を見られる")
    void adminAddsAndRemovesCustomers() {
        String id = read(create(name), "$.id");
        String aliceId = idOf("org.alice@example.com");

        MvcTestResult added = addMember(id, " Org.Alice@Example.com ", admin);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        assertThat(added).bodyJson().extractingPath("$.id").isEqualTo(aliceId);
        assertThat(added).bodyJson().extractingPath("$.displayName").isEqualTo("アリス");
        assertThat(addMember(id, "org.alice@example.com", admin)).hasStatus(HttpStatus.CREATED);
        assertThat(memberEmails(id)).containsExactly("org.alice@example.com");
        assertThat(mine(alice)).contains(name);

        assertThat(delete("/api/organizations/" + id + "/members/" + aliceId, admin))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(memberEmails(id)).isEmpty();
        assertThat(mine(alice)).doesNotContain(name);
    }

    @Test
    @Requirement(id = "R69-0-192")
    void onlyKnownCustomersCanJoin() {
        String id = read(create(name), "$.id");

        assertThat(addMember(id, "nobody@example.com", admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(addMember(id, "org.agent@example.com", admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(addMember(id, "not an address", admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(addMember(UUID.randomUUID().toString(), "org.alice@example.com", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/organizations/" + UUID.randomUUID() + "/members", admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/organizations/" + UUID.randomUUID() + "/members/" + UUID.randomUUID(), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private MvcTestResult create(String organizationName) {
        return post("/api/organizations", Map.of("name", organizationName), admin);
    }

    private MvcTestResult addMember(String id, String email, RequestPostProcessor as) {
        return post("/api/organizations/" + id + "/members", Map.of("email", email), as);
    }

    private List<String> names() {
        MvcTestResult result = get("/api/organizations", admin);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].name");
    }

    private List<String> memberEmails(String id) {
        MvcTestResult result = get("/api/organizations/" + id + "/members", admin);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].email");
    }

    private List<String> mine(RequestPostProcessor as) {
        MvcTestResult result = get("/api/organizations/mine", as);
        assertThat(result).hasStatusOk();
        return readAll(result, "$[*].name");
    }
}
