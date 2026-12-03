package com.example.backend.branding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.tenant.domain.TenantId;
import com.jayway.jsonpath.JsonPath;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class BrandingApiTest extends ApiTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 3};

    private String slug;
    private String other;
    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor otherAdmin;

    @BeforeEach
    void setUp() {
        String run = UUID.randomUUID().toString().substring(0, 8);
        slug = "brand" + run;
        other = "plain" + run;
        TenantId tenant = createTenant(slug);
        TenantId otherTenant = createTenant(other);
        admin = signedInAt(tenant, slug, "brand.admin" + run + "@example.com", "ブランド 管理者", "ADMIN");
        agent = signedInAt(tenant, slug, "brand.agent" + run + "@example.com", "ブランド 担当者", "AGENT");
        otherAdmin = signedInAt(otherTenant, other, "plain.admin" + run + "@example.com", "別の 管理者", "ADMIN");
    }

    @Test
    void anyoneSeesTheNameOfTheServiceDesk() {
        assertThat(get("/api/branding", inTenant(slug)))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"name\": \"" + slug + "\", \"logoUpdatedAt\": null}");
    }

    @Test
    void administratorsRenameOnlyTheirOwnServiceDesk() {
        assertThat(put("/api/settings/branding", Map.of("name", "  ブランド商事  "), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("ブランド商事");

        assertThat(read(get("/api/branding", inTenant(slug)), "$.name")).isEqualTo("ブランド商事");
        assertThat(read(get("/api/branding", inTenant(other)), "$.name")).isEqualTo(other);
        assertThat(JsonPath.<List<String>>read(body(get("/api/audit-log", admin)), "$.entries[*].action"))
                .containsExactly("TENANT_RENAMED");
        assertThat(JsonPath.<List<String>>read(body(get("/api/audit-log", otherAdmin)), "$.entries[*].action"))
                .isEmpty();
    }

    @Test
    void aNameIsRequiredAndOnlyAdministratorsChangeIt() {
        assertThat(put("/api/settings/branding", Map.of("name", " "), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/branding", Map.of("name", "あ".repeat(101)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/branding", Map.of("name", "担当者の名前"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/settings/branding", Map.of("name", "名無し"), inTenant(slug)))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(put("/api/settings/branding", Map.of("name", "あ".repeat(100)), admin))
                .hasStatusOk();
        assertThat(read(get("/api/branding", inTenant(other)), "$.name")).isEqualTo(other);
    }

    @Test
    void theLogoIsShownToAnyoneOfItsTenantOnly() {
        MvcTestResult set = upload(PNG, admin);

        assertThat(set).hasStatusOk();
        assertThat(read(set, "$.logoUpdatedAt")).isNotNull();
        MvcTestResult shown = get("/api/branding/logo", inTenant(slug));
        assertThat(shown).hasStatusOk().hasContentType("image/png");
        assertThat(shown.getResponse().getContentAsByteArray()).isEqualTo(PNG);
        assertThat(get("/api/branding/logo", inTenant(other))).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(upload(JPEG, admin)).hasStatusOk();
        assertThat(get("/api/branding/logo", inTenant(slug))).hasContentType("image/jpeg");
        assertThat(JsonPath.<List<String>>read(body(get("/api/audit-log", admin)), "$.entries[*].action"))
                .containsExactly("TENANT_LOGO_CHANGED", "TENANT_LOGO_CHANGED");
    }

    @Test
    void theLogoIsASmallImageSetByAdministrators() {
        assertThat(upload("<svg/>".getBytes(java.nio.charset.StandardCharsets.UTF_8), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload(Arrays.copyOf(PNG, 512 * 1024 + 1), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload(PNG, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(upload(PNG, inTenant(slug))).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/branding/logo", inTenant(slug))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(upload(Arrays.copyOf(PNG, 512 * 1024), admin)).hasStatusOk();
    }

    @Test
    void administratorsRemoveTheLogo() {
        upload(PNG, admin);
        upload(PNG, otherAdmin);

        assertThat(delete("/api/settings/branding/logo", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/settings/branding/logo", admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.logoUpdatedAt")
                .isNull();
        assertThat(delete("/api/settings/branding/logo", admin)).hasStatusOk();

        assertThat(get("/api/branding/logo", inTenant(slug))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/branding/logo", inTenant(other))).hasStatusOk();
        assertThat(JsonPath.<List<String>>read(body(get("/api/audit-log", admin)), "$.entries[*].action"))
                .containsExactly("TENANT_LOGO_REMOVED", "TENANT_LOGO_CHANGED");
    }

    @Test
    void mailIsSentInTheNameOfTheServiceDesk() {
        put("/api/settings/branding", Map.of("name", "ブランド商事"), admin);
        String invited = "invited." + slug + "@example.com";

        assertThat(post("/api/users", Map.of("email", invited, "displayName", "新人", "role", "AGENT"), admin))
                .hasStatus(HttpStatus.CREATED);

        List<ReceivedMail> mails = mailpit.receivedBy(invited);
        assertThat(mails).hasSize(1);
        assertThat(mails.getFirst().fromName()).isEqualTo("ブランド商事");
    }

    private MvcTestResult upload(byte[] image, RequestPostProcessor as) {
        return mvc.put()
                .uri("/api/settings/branding/logo")
                .with(as)
                .with(csrf())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .content(image)
                .exchange();
    }
}
