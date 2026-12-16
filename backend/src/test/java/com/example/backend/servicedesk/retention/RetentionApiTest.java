package com.example.backend.servicedesk.retention;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.retention.application.RetentionClock;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class RetentionApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();
    private static final Map<String, Integer> FIVE_YEARS =
            Map.of("requestYears", 5, "attachmentYears", 3, "serviceFileDays", 30, "endedCompanyDays", 90);

    @Autowired
    private RetentionClock retention;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String itServiceKey = "";
    private String typeId = "";
    private String company = "";

    @BeforeEach
    void setUp() {
        run = RUNS.incrementAndGet() + "x" + System.nanoTime();
        admin = signedIn(email("admin"), "管理 太郎", "ADMIN");
        agent = signedIn(email("agent"), "担当 花子", "AGENT");
        alice = signedIn(email("alice"), "アリス", "CUSTOMER");
        itServiceKey = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "保存期間", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        String organization = read(post("/api/organizations", Map.of("name", "保存の拠点 " + run), admin), "$.id");
        assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", email("alice")), admin))
                .hasStatus(HttpStatus.CREATED);
        company = jdbc.sql("SELECT company_id::text FROM organizations WHERE id = :id::uuid")
                .param("id", organization)
                .query(String.class)
                .single();
    }

    @AfterEach
    void stopRetention() {
        assertThat(delete("/api/settings/retention", admin)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R59-1-1", value = "管理者だけが、データの保存期間と削除の保留を決められる")
    void onlyAnAdminSetsTheRetentionAndTheHolds() {
        for (RequestPostProcessor someone : List.of(agent, alice)) {
            assertThat(get("/api/settings/retention", someone)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(put("/api/settings/retention", FIVE_YEARS, someone)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(get("/api/legal-holds", someone)).hasStatus(HttpStatus.FORBIDDEN);
            assertThat(post("/api/legal-holds", Map.of("companyId", company), someone))
                    .hasStatus(HttpStatus.FORBIDDEN);
        }
    }

    @Test
    @Requirement(id = "R59-1-2", value = "添付ファイルの保存期間は依頼の保存期間より長くできない")
    void attachmentsAreNotKeptLongerThanRequests() {
        assertThat(put("/api/settings/retention", policy(5, 6, 30), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(0, 0, 30), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(31, 1, 30), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(5, 0, 30), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(5, 5, -1), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(5, 5, 3651), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(5, 5, 30, -1), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(5, 5, 30, 3651), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put("/api/settings/retention", policy(30, 30, 3650, 3650), admin))
                .hasStatusOk();
        assertThat(put("/api/settings/retention", policy(1, 1, 0), admin))
                .bodyJson()
                .extractingPath("$.policy.requestYears")
                .isEqualTo(1);
        MvcTestResult log = get("/api/audit-log?area=USERS", admin);
        String days = "$.entries[?(@.action == 'RETENTION_CHANGED')].changes[?(@.field == 'serviceFileDays')]";
        assertThat(readAll(log, days + ".before")).first().isEqualTo("3650");
        assertThat(readAll(log, days + ".after")).first().isEqualTo("0");
        assertThat(get("/api/settings/retention", admin))
                .bodyJson()
                .extractingPath("$.policy.serviceFileDays")
                .isEqualTo(0);
    }

    @Test
    @Requirement(id = "R59-1-3", value = "毎日の削除は、保存期間を過ぎた終わった依頼、古い添付ファイル、公開の期限を過ぎた配布ファイルを消し、削除の保留を付けた依頼と顧客企業の依頼は残す")
    void theDailyRunDeletesClosedRequestsPastTheRetentionExceptHeldOnes() {
        String old = closed("古い依頼");
        String held = closed("保留した依頼");
        String recent = closed("新しい依頼");
        String open = submit("対応中の依頼");
        int dueBefore = dueRequests();
        age(old, 6);
        age(held, 6);
        age(open, 6);
        assertThat(dueRequests()).isEqualTo(dueBefore + 2);
        assertThat(get("/api/settings/retention", admin))
                .bodyJson()
                .extractingPath("$.policy")
                .isNull();

        assertThat(post("/api/legal-holds", Map.of("requestKey", held), admin)).hasStatusOk();
        assertThat(dueRequests()).isEqualTo(dueBefore + 1);
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();
        assertThat(get("/api/settings/retention", admin))
                .bodyJson()
                .extractingPath("$.due.requests")
                .isEqualTo(dueBefore + 1);
        retention.tick();

        assertThat(get("/api/requests/" + old, admin)).hasStatus(HttpStatus.NOT_FOUND);
        for (String kept : List.of(held, recent, open)) {
            assertThat(get("/api/requests/" + kept, admin)).hasStatusOk();
        }
        MvcTestResult log = get("/api/audit-log?area=USERS", admin);
        assertThat(purgedRequests(log)).contains(old);
        assertThat(readAll(log, "$.entries[?(@.action == 'LEGAL_HOLD_PLACED')].subject"))
                .contains(held + " 保留した依頼");
        assertThat(readAll(log, "$.entries[?(@.action == 'RETENTION_CHANGED')].changes[*].after"))
                .contains("5", "3", "30");
    }

    @Test
    @Requirement(id = "I12", value = "毎日の削除が動いている間に付けた削除の保留も、その削除より先に付いたものとして守られる")
    void aHoldPlacedWhileTheDailyRunWorksKeepsTheRequest() throws InterruptedException {
        String held = closed("削除の最中に保留した依頼");
        age(held, 6);
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();
        CountDownLatch placed = new CountDownLatch(1);

        CompletableFuture<Void> holding = CompletableFuture.runAsync(() -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> {
                    jdbc.sql("""
                                    INSERT INTO legal_holds (request_id, placed_by)
                                    SELECT r.id, u.id FROM service_requests r JOIN services s ON s.id = r.service_id,
                                        users u
                                    WHERE s.key || '-' || r.number = :key AND u.email = :admin
                                    """)
                            .param("key", held)
                            .param("admin", email("admin"))
                            .update();
                    placed.countDown();
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
        placed.await();
        retention.tick();
        holding.join();

        assertThat(get("/api/requests/" + held, admin)).hasStatusOk();
        assertThat(readAll(get("/api/legal-holds", admin), "$[*].request.key")).contains(held);
    }

    @Test
    @Requirement(id = "R59-1-3")
    void aHoldOnTheCompanyKeepsTheRequestsOfItsCustomers() {
        String key = closed("会社ごと保留");
        age(key, 6);
        assertThat(post("/api/legal-holds", Map.of("companyId", company), admin))
                .hasStatusOk();
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();

        retention.tick();
        assertThat(get("/api/requests/" + key, admin)).hasStatusOk();

        MvcTestResult holds = get("/api/legal-holds", admin);
        String hold =
                readAll(holds, "$[?(@.company.id == '" + company + "')].id").getFirst();
        assertThat(delete("/api/legal-holds/" + hold, admin)).hasStatusOk();
        retention.tick();
        assertThat(get("/api/requests/" + key, admin)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @Requirement(id = "R59-1-3")
    void oldAttachmentsAndExpiredServiceFilesAreDeletedToo() {
        String kept = closed("添付のある依頼");
        String held = closed("保留した添付");
        String oldAttachment = attach(kept, 4);
        String newAttachment = attach(kept, 1);
        String heldAttachment = attach(held, 4);
        assertThat(post("/api/legal-holds", Map.of("requestKey", held), admin)).hasStatusOk();
        String expired = serviceFile(31);
        String fresh = serviceFile(29);
        assertThat(post("/api/settings/retention/preview", FIVE_YEARS, admin))
                .bodyJson()
                .extractingPath("$.serviceFiles")
                .satisfies(count -> assertThat((Integer) count).isPositive());
        assertThat(post("/api/settings/retention/preview", FIVE_YEARS, admin))
                .bodyJson()
                .extractingPath("$.attachments")
                .satisfies(count -> assertThat((Integer) count).isPositive());
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();

        retention.tick();

        assertThat(exists("attachments", oldAttachment)).isFalse();
        assertThat(exists("attachments", newAttachment)).isTrue();
        assertThat(exists("attachments", heldAttachment)).isTrue();
        assertThat(exists("service_files", expired)).isFalse();
        assertThat(exists("service_files", fresh)).isTrue();
        assertThat(readAll(
                        get("/api/audit-log?area=USERS", admin),
                        "$.entries[?(@.action == 'DATA_PURGED')].changes[?(@.field == 'deletedAttachments')].after"))
                .first()
                .isNotEqualTo("0");
        assertThat(readAll(
                        get("/api/audit-log?area=USERS", admin),
                        "$.entries[?(@.action == 'DATA_PURGED')].changes[?(@.field == 'deletedServiceFiles')].after"))
                .first()
                .isNotEqualTo("0");
    }

    @Test
    @Requirement(id = "R69-0-395", value = "依頼の保存期間の設定を外すと、何も消されない")
    void withoutARetentionSettingNothingIsDeleted() {
        String old = closed("設定を外した後の古い依頼");
        String open = submit("設定を外した後の会社の依頼");
        age(old, 6);
        String oldAttachment = attach(old, 4);
        String expired = serviceFile(31);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        String ended = contract(serviceIdOf(itServiceKey), today.minusYears(1), today.minusDays(200));
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();

        assertThat(delete("/api/settings/retention", admin)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(get("/api/settings/retention", admin))
                .bodyJson()
                .extractingPath("$.policy")
                .isNull();
        int purgesBefore = readAll(
                        get("/api/audit-log?area=USERS", admin), "$.entries[?(@.action == 'DATA_PURGED')].id")
                .size();
        retention.tick();

        for (String kept : List.of(old, open)) {
            assertThat(get("/api/requests/" + kept, admin)).hasStatusOk();
        }
        assertThat(exists("attachments", oldAttachment)).isTrue();
        assertThat(exists("service_files", expired)).isTrue();
        assertThat(jdbc.sql("SELECT count(*) FROM users WHERE email = :email")
                        .param("email", email("alice"))
                        .query(Integer.class)
                        .single())
                .isOne();
        assertThat(readAll(get("/api/audit-log?area=USERS", admin), "$.entries[?(@.action == 'DATA_PURGED')].id"))
                .hasSize(purgesBefore);
        assertThat(delete("/api/contracts/" + ended, admin)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    @Requirement(id = "R59-1-4", value = "削除の保留は、ある顧客企業か依頼のどちらか 1 つに付ける")
    void aHoldNamesExactlyOneThingThatExists() {
        assertThat(post("/api/legal-holds", Map.of(), admin)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/legal-holds", Map.of("companyId", company, "requestKey", "XX-1"), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/legal-holds", Map.of("companyId", UUID.randomUUID()), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(post("/api/legal-holds", Map.of("requestKey", itServiceKey + "-999"), admin))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(delete("/api/legal-holds/" + UUID.randomUUID(), admin)).hasStatus(HttpStatus.NOT_FOUND);

        String companyName = jdbc.sql("SELECT name FROM customer_companies WHERE id = :id::uuid")
                .param("id", company)
                .query(String.class)
                .single();
        assertThat(post("/api/legal-holds", Map.of("companyId", company), admin))
                .hasStatusOk();
        assertThat(heldSubjects("LEGAL_HOLD_PLACED")).containsOnlyOnce(companyName);
        MvcTestResult twice = post("/api/legal-holds", Map.of("companyId", company), admin);
        assertThat(readAll(twice, "$[?(@.company.id == '" + company + "')].placedBy"))
                .containsExactly("管理 太郎");
        String key = closed("二度保留する依頼");
        assertThat(post("/api/legal-holds", Map.of("requestKey", key), admin)).hasStatusOk();
        assertThat(heldSubjects("LEGAL_HOLD_PLACED")).containsOnlyOnce(key + " 二度保留する依頼");
        assertThat(post("/api/legal-holds", Map.of("requestKey", key), admin)).hasStatusOk();
        assertThat(heldSubjects("LEGAL_HOLD_PLACED")).containsOnlyOnce(companyName, key + " 二度保留する依頼");

        String hold = readAll(get("/api/legal-holds", admin), "$[?(@.company.id == '" + company + "')].id")
                .getFirst();
        assertThat(readAll(delete("/api/legal-holds/" + hold, admin), "$[*].request.key"))
                .contains(key);
        assertThat(heldSubjects("LEGAL_HOLD_LIFTED")).containsOnlyOnce(companyName);
    }

    private List<String> heldSubjects(String action) {
        return readAll(get("/api/audit-log?area=USERS", admin), "$.entries[?(@.action == '" + action + "')].subject");
    }

    @Test
    @Requirement(id = "R59-2-1", value = "契約がすべて終わった顧客企業は、最後の契約の終わりから決めた日数の後に、依頼と資産を消し、お客様のアカウントを止めて名前とメールアドレスを消す")
    void theDataOfACompanyIsDeletedSomeDaysAfterItsLastContractEnds() {
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();
        retention.tick();
        String bob = email("bob");
        signedIn(bob, "ボブ", "CUSTOMER");
        String organization =
                read(post("/api/organizations", Map.of("name", "別の拠点 " + run, "companyId", company), admin), "$.id");
        assertThat(post("/api/organizations/" + organization + "/members", Map.of("email", bob), admin))
                .hasStatus(HttpStatus.CREATED);
        String open = submit("契約の終わった会社の依頼");
        String held = submit("保留した依頼");
        assertThat(post("/api/legal-holds", Map.of("requestKey", held), admin)).hasStatusOk();
        String service = serviceIdOf(itServiceKey);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        contract(service, today.minusYears(2), today.minusDays(200));
        contract(service, today.minusYears(1), today.minusDays(91));
        String assetType =
                read(post("/api/asset-types", Map.of("name", "端末 " + run, "attributes", List.of()), admin), "$.id");
        String asset = read(
                post(
                        "/api/assets",
                        Map.of(
                                "typeId",
                                assetType,
                                "name",
                                "会社の端末 " + run,
                                "attributes",
                                Map.of(),
                                "customer",
                                Map.of("kind", "COMPANY", "id", company)),
                        admin),
                "$.id");
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();
        assertThat(JsonPath.<Integer>read(body(get("/api/settings/retention", admin)), "$.due.endedCompanies"))
                .isPositive();

        retention.tick();

        assertThat(get("/api/requests/" + open, admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(get("/api/requests/" + held, admin)).hasStatusOk();
        assertThat(get("/api/assets/" + asset, admin)).hasStatus(HttpStatus.NOT_FOUND);
        for (String customer : List.of(email("alice"), bob)) {
            assertThat(jdbc.sql("SELECT count(*) FROM users WHERE email = :email")
                            .param("email", customer)
                            .query(Integer.class)
                            .single())
                    .isZero();
        }
        assertThat(jdbc.sql("""
                        SELECT count(*) FROM users u
                        JOIN organization_members m ON m.user_id = u.id
                        WHERE m.organization_id = :organization::uuid AND u.display_name = '削除したお客様'
                          AND u.deactivated_at IS NOT NULL AND u.password_hash IS NULL
                        """)
                        .param("organization", organization)
                        .query(Integer.class)
                        .single())
                .isOne();
        MvcTestResult log = get("/api/audit-log?area=USERS", admin);
        assertThat(purgedRequests(log)).contains(open);
        String purged = "$.entries[?(@.action == 'DATA_PURGED')].changes[?(@.field == '%s')].after";
        assertThat(readAll(log, purged.formatted("deletedAssets"))).first().isNotEqualTo("0");
        assertThat(readAll(log, purged.formatted("anonymizedCustomers")))
                .first()
                .isEqualTo("2");

        retention.tick();
        assertThat(readAll(get("/api/audit-log?area=USERS", admin), "$.entries[?(@.action == 'DATA_PURGED')].id"))
                .hasSameSizeAs(readAll(log, "$.entries[?(@.action == 'DATA_PURGED')].id"));
    }

    @Test
    @Requirement(id = "R59-2-2", value = "終わっていない契約か、決めた日数がまだ過ぎていない契約がある顧客企業のデータは消さない")
    void aCompanyWithAContractThatEndedLatelyOrNeverEndsKeepsItsData() {
        String key = submit("契約中の会社の依頼");
        String service = serviceIdOf(itServiceKey);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        contract(service, today.minusYears(1), today.minusDays(90));
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();

        retention.tick();
        assertThat(get("/api/requests/" + key, admin)).hasStatusOk();

        contract(service, today.minusYears(3), null);
        assertThat(put("/api/settings/retention", policy(5, 3, 30, 0), admin)).hasStatusOk();
        retention.tick();
        assertThat(get("/api/requests/" + key, admin)).hasStatusOk();
    }

    @Test
    @Requirement(id = "R59-2-3", value = "削除の保留を付けた顧客企業のデータは、契約が終わっても消さない")
    void aHeldCompanyKeepsItsDataAfterItsContractsEnd() {
        String key = submit("保留した会社の依頼");
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        contract(serviceIdOf(itServiceKey), today.minusYears(1), today.minusDays(100));
        assertThat(post("/api/legal-holds", Map.of("companyId", company), admin))
                .hasStatusOk();
        assertThat(put("/api/settings/retention", FIVE_YEARS, admin)).hasStatusOk();

        retention.tick();

        assertThat(get("/api/requests/" + key, admin)).hasStatusOk();
        assertThat(jdbc.sql("SELECT count(*) FROM users WHERE email = :email")
                        .param("email", email("alice"))
                        .query(Integer.class)
                        .single())
                .isOne();
    }

    private String contract(String service, LocalDate startsOn, @Nullable LocalDate endsOn) {
        Map<String, @Nullable Object> body = new HashMap<>();
        body.put("serviceId", service);
        body.put("companyId", company);
        body.put("startsOn", startsOn.toString());
        body.put("endsOn", endsOn == null ? null : endsOn.toString());
        MvcTestResult created = post("/api/contracts", body, admin);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.id");
    }

    private int dueRequests() {
        return JsonPath.<Integer>read(body(post("/api/settings/retention/preview", FIVE_YEARS, admin)), "$.requests");
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String closed(String summary) {
        String key = submit(summary);
        assertThat(transition(key, "RESOLVED", admin)).hasStatusOk();
        return key;
    }

    private void age(String key, int years) {
        jdbc.sql("""
                        UPDATE service_requests SET updated_at = now() - make_interval(years => :years)
                        WHERE id = (SELECT r.id FROM service_requests r JOIN services s ON s.id = r.service_id
                                    WHERE s.key || '-' || r.number = :key)
                        """).param("years", years).param("key", key).update();
    }

    private String attach(String key, int yearsAgo) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO attachments (id, uploader_id, file_name, content_type, size_bytes, content,
                            uploaded_at, request_id)
                        SELECT :id, r.reporter_id, 'a.txt', 'text/plain', 1, '\\x41'::bytea,
                            now() - make_interval(years => :years), r.id
                        FROM service_requests r JOIN services s ON s.id = r.service_id
                        WHERE s.key || '-' || r.number = :key
                        """).param("id", id).param("years", yearsAgo).param("key", key).update();
        return id.toString();
    }

    private String serviceFile(int daysExpired) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO service_files (id, service_id, title, file_name, content_type, size, content,
                            audience, state, uploader_id, expires_at)
                        SELECT :id, s.id, '手順書', 'a.txt', 'text/plain', 1, '\\x41'::bytea, 'STAFF', 'PUBLISHED',
                            :uploader::uuid, now() - make_interval(days => :days)
                        FROM services s WHERE s.key = :itService
                        """)
                .param("id", id)
                .param("uploader", idOf(email("admin")))
                .param("days", daysExpired)
                .param("itService", itServiceKey)
                .update();
        return id.toString();
    }

    private boolean exists(String table, String id) {
        return jdbc.sql("SELECT count(*) FROM " + table + " WHERE id = :id::uuid")
                        .param("id", id)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    private static Map<String, Integer> policy(int requestYears, int attachmentYears, int serviceFileDays) {
        return policy(requestYears, attachmentYears, serviceFileDays, 90);
    }

    private static Map<String, Integer> policy(
            int requestYears, int attachmentYears, int serviceFileDays, int endedCompanyDays) {
        return Map.of(
                "requestYears",
                requestYears,
                "attachmentYears",
                attachmentYears,
                "serviceFileDays",
                serviceFileDays,
                "endedCompanyDays",
                endedCompanyDays);
    }

    private String email(String who) {
        return "retention." + run + "." + who + "@example.com";
    }

    private static List<String> purgedRequests(MvcTestResult log) {
        return readAll(log, "$.entries[?(@.action == 'DATA_PURGED')].changes[?(@.field == 'deletedRequests')].after")
                .stream()
                .flatMap(keys -> Arrays.stream(keys.split(" ")))
                .toList();
    }
}
