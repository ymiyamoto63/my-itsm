package com.example.backend.platform.branding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    private String run = "";
    private String adminEmail = "";
    private RequestPostProcessor admin = anonymous();
    private RequestPostProcessor agent = anonymous();

    @BeforeEach
    void setUp() {
        run = UUID.randomUUID().toString().substring(0, 8);
        adminEmail = "brand.admin" + run + "@example.com";
        admin = signedIn(adminEmail, "ブランド 管理者", "ADMIN");
        agent = signedIn("brand.agent" + run + "@example.com", "ブランド 担当者", "AGENT");
    }

    @Test
    @Requirement(id = "R69-0-132", value = "管理者が決めたサービスデスクの名前・ブランドの色・ロゴは、ログインしていない人を含むすべての人に見える")
    void anyoneSeesTheNameOfTheServiceDesk() {
        assertThat(put("/api/settings/branding", Map.of("name", "サポート " + run), admin))
                .hasStatusOk();

        assertThat(get("/api/branding", anonymous()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("サポート " + run);
    }

    @Test
    @Requirement(id = "R69-0-135")
    void administratorsRenameTheServiceDesk() {
        assertThat(put("/api/settings/branding", Map.of("name", "  ブランド商事 " + run + "  "), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("ブランド商事 " + run);

        assertThat(read(get("/api/branding", agent), "$.name")).isEqualTo("ブランド商事 " + run);
        assertThat(actionsOf(adminEmail)).containsExactly("SERVICE_DESK_RENAMED");
    }

    @Test
    @Requirement(id = "R69-0-135", value = "名前・ブランドの色・ロゴの変更は監査ログに残り、同じ名前や色に変えたときは残らない")
    void renamingToTheSameNameLeavesNoTrace() {
        put("/api/settings/branding", Map.of("name", "同じ名前 " + run), admin);
        put("/api/settings/branding", Map.of("name", "同じ名前 " + run), admin);

        assertThat(actionsOf(adminEmail)).containsExactly("SERVICE_DESK_RENAMED");
    }

    @Test
    @Requirement(id = "R69-0-133", value = "サービスデスクの名前は 1〜100 文字で、名前・ブランドの色・ロゴを変えられるのは管理者だけ")
    void aNameIsRequiredAndOnlyAdministratorsChangeIt() {
        assertThat(put("/api/settings/branding", Map.of("name", " "), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/branding", Map.of("name", "あ".repeat(101)), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/branding", Map.of("name", "担当者の名前"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/settings/branding", Map.of("name", "名無し"), anonymous()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(put("/api/settings/branding", Map.of("name", "あ".repeat(100)), admin))
                .hasStatusOk();
        assertThat(read(get("/api/branding", anonymous()), "$.name")).isEqualTo("あ".repeat(100));
    }

    @Test
    @Requirement(id = "R69-0-132")
    void administratorsChooseTheBrandColorThatEveryoneSees() {
        put("/api/settings/branding/color", Map.of("color", "INDIGO"), admin);
        int before = actionsOf(adminEmail).size();
        assertThat(put("/api/settings/branding/color", Map.of("color", "TEAL"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.color")
                .isEqualTo("TEAL");
        put("/api/settings/branding/color", Map.of("color", "TEAL"), admin);

        assertThat(read(get("/api/branding", anonymous()), "$.color")).isEqualTo("TEAL");
        assertThat(actionsOf(adminEmail)).hasSize(before + 1).first().isEqualTo("BRAND_COLOR_CHANGED");
        assertThat(put("/api/settings/branding/color", Map.of("color", "PINK"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/branding/color", Map.of("color", "ROSE"), agent))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/settings/branding/color", Map.of("color", "INDIGO"), admin))
                .hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-132")
    void theLogoIsShownToAnyone() {
        MvcTestResult set = upload(PNG, admin);

        assertThat(set).hasStatusOk();
        assertThat(read(set, "$.logoUpdatedAt")).isNotNull();
        MvcTestResult shown = get("/api/branding/logo", anonymous());
        assertThat(shown).hasStatusOk().hasContentType("image/png");
        assertThat(shown.getResponse().getContentAsByteArray()).isEqualTo(PNG);

        assertThat(upload(JPEG, admin)).hasStatusOk();
        assertThat(get("/api/branding/logo", anonymous())).hasContentType("image/jpeg");
        assertThat(actionsOf(adminEmail)).containsExactly("LOGO_CHANGED", "LOGO_CHANGED");
    }

    @Test
    @Requirement(id = "R69-0-134", value = "ロゴは 512 KB までの PNG・JPEG・GIF・WebP の画像だけを受け付ける")
    void theLogoIsASmallImageSetByAdministrators() {
        delete("/api/settings/branding/logo", admin);

        assertThat(upload("<svg/>".getBytes(StandardCharsets.UTF_8), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload(Arrays.copyOf(PNG, 512 * 1024 + 1), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(upload(PNG, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(upload(PNG, anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/branding/logo", anonymous())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(upload(Arrays.copyOf(PNG, 512 * 1024), admin)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-133")
    void administratorsRemoveTheLogo() {
        upload(PNG, admin);

        assertThat(delete("/api/settings/branding/logo", agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/settings/branding/logo", admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.logoUpdatedAt")
                .isNull();
        assertThat(delete("/api/settings/branding/logo", admin)).hasStatusOk();
        assertThat(delete("/api/settings/branding/logo", admin)).hasStatusOk();

        assertThat(get("/api/branding/logo", anonymous())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(actionsOf(adminEmail)).containsExactly("LOGO_REMOVED", "LOGO_CHANGED");
    }

    @Test
    @Requirement(id = "R69-0-136", value = "送信するメールの差出人の名前は、サービスデスクの名前になる")
    void mailIsSentInTheNameOfTheServiceDesk() {
        put("/api/settings/branding", Map.of("name", "ブランド商事 " + run), admin);
        String invited = "invited." + run + "@example.com";

        assertThat(post("/api/users", Map.of("email", invited, "displayName", "新人", "role", "AGENT"), admin))
                .hasStatus(HttpStatus.CREATED);

        List<ReceivedMail> mails = mailpit.receivedBy(invited);
        assertThat(mails).hasSize(1);
        assertThat(mails.getFirst().fromName()).isEqualTo("ブランド商事 " + run);
    }

    private List<String> actionsOf(String email) {
        return jdbc.sql("""
                        SELECT e.action FROM audit_entries e JOIN users u ON u.id = e.actor_id
                        WHERE u.email = :email
                        ORDER BY e.occurred_at DESC, e.id DESC
                        """).param("email", email).query(String.class).list().stream()
                .map(Objects::requireNonNull)
                .toList();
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
