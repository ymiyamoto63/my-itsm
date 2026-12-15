package com.example.backend.servicedesk.vendor;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class VendorApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "w" + System.nanoTime();
        admin = signedIn("vendors.admin@example.com", "管理 太郎", "ADMIN");
        agent = signedIn("vendors.agent@example.com", "担当者", "AGENT");
        alice = signedIn("vendors.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "委託先", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R60-2-1", value = "管理者は委託先の名前と連絡先を登録・変更・削除でき、スタッフはその一覧を見られる")
    void anAdminKeepsTheListOfVendorsAndStaffSeeIt() {
        MvcTestResult added = post("/api/vendors", vendor("回線事業者 " + run, "03-0000-0000"), admin);
        assertThat(added).hasStatus(HttpStatus.CREATED);
        String id = read(added, "$.id");

        assertThat(readAll(get("/api/vendors", agent), "$[*].name")).contains("回線事業者 " + run);
        assertThat(put("/api/vendors/" + id, vendor("回線事業者 A " + run, "support@vendor.test"), admin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.contact")
                .isEqualTo("support@vendor.test");
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin), "$.entries[?(@.action == 'VENDOR_ADDED')].subject"))
                .contains("回線事業者 " + run);
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'VENDOR_CHANGED')].changes[0].after"))
                .contains("回線事業者 A " + run + " (support@vendor.test)");

        assertThat(post("/api/vendors", vendor("回線事業者 A " + run, ""), admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(post("/api/vendors", vendor("", ""), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/vendors", vendor("x".repeat(101), ""), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/vendors", vendor("別の会社 " + run, ""), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put("/api/vendors/" + id, vendor("別の会社", ""), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(delete("/api/vendors/" + id, agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/vendors", alice)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(delete("/api/vendors/" + id, admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(readAll(get("/api/vendors", agent), "$[*].id")).doesNotContain(id);
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'VENDOR_REMOVED')].subject"))
                .contains("回線事業者 A " + run);
        assertThat(delete("/api/vendors/" + id, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R60-2-2", value = "スタッフは依頼ごとに委託先と先方の問い合わせ番号を記録し、外せる")
    void staffRecordTheVendorAndItsTicketNumberOnARequest() {
        String vendor = read(post("/api/vendors", vendor("メーカー " + run, ""), admin), "$.id");
        String key = submit();
        String uri = "/api/requests/" + key + "/vendor";

        assertThat(get(uri, agent)).bodyJson().extractingPath("$.vendor").isNull();
        assertThat(put(uri, Map.of("vendorId", vendor, "reference", " CASE-123 "), agent))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"vendor": {"name": "メーカー %s"}, "reference": "CASE-123"}
                        """.formatted(run));
        assertThat(get(uri, agent)).bodyJson().extractingPath("$.reference").isEqualTo("CASE-123");
        assertThat(put(uri, Map.of("vendorId", UUID.randomUUID(), "reference", ""), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(uri, Map.of("vendorId", vendor, "reference", "x".repeat(101)), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(uri, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(uri, Map.of("vendorId", vendor, "reference", ""), alice)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(delete("/api/vendors/" + vendor, admin)).hasStatus(HttpStatus.CONFLICT);
        assertThat(delete(uri, agent)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get(uri, agent)).bodyJson().extractingPath("$.vendor").isNull();
        assertThat(delete("/api/vendors/" + vendor, admin)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R60-2-3", value = "エージェントは扱わないサービスの依頼に委託先を記録できない")
    void aVendorIsNotRecordedOnARequestOfAServiceTheAgentDoesNotHandle() {
        String vendor = read(post("/api/vendors", vendor("保守業者 " + run, ""), admin), "$.id");
        String key = submit();
        RequestPostProcessor stranger = signedIn("vendors.stranger@example.com", "別の担当者", "AGENT");
        handOnlyTo(itServiceKey, List.of("vendors.agent@example.com"), admin);

        assertThat(get("/api/requests/" + key + "/vendor", stranger)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/requests/" + key + "/vendor", Map.of("vendorId", vendor, "reference", ""), stranger))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put("/api/requests/" + key + "/vendor", Map.of("vendorId", vendor, "reference", ""), agent))
                .hasStatusOk();
    }

    @Test
    @Requirement(id = "R69-0-397", value = "依頼に記録された委託先は消せない")
    void aVendorRecordedOnARequestCannotBeRemoved() {
        String vendor = read(post("/api/vendors", vendor("記録済みの業者 " + run, ""), admin), "$.id");
        String key = submit();
        assertThat(put("/api/requests/" + key + "/vendor", Map.of("vendorId", vendor, "reference", "T-1"), agent))
                .hasStatusOk();

        assertThat(delete("/api/vendors/" + vendor, admin)).hasStatus(HttpStatus.CONFLICT);

        assertThat(readAll(get("/api/vendors", agent), "$[*].id")).contains(vendor);
        assertThat(get("/api/requests/" + key + "/vendor", agent))
                .bodyJson()
                .extractingPath("$.vendor.name")
                .isEqualTo("記録済みの業者 " + run);
        assertThat(readAll(
                        get("/api/audit-log?area=SERVICES", admin),
                        "$.entries[?(@.action == 'VENDOR_REMOVED')].subject"))
                .doesNotContain("記録済みの業者 " + run);
    }

    private static Map<String, String> vendor(String name, String contact) {
        return Map.of("name", name, "contact", contact);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "回線が切れた " + run, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
