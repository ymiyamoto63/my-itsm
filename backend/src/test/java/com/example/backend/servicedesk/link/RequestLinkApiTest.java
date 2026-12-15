package com.example.backend.servicedesk.link;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class RequestLinkApiTest extends ApiTest {

    private static final AtomicInteger KEYS = new AtomicInteger();

    @Autowired
    private DataSource dataSource;

    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private RequestPostProcessor admin;
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("link.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("link.agent@example.com", "担当者", "AGENT");
        alice = signedIn("link.alice@example.com", "アリス", "CUSTOMER");
        itServiceKey = "LK" + KEYS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "関連付け", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-49", value = "スタッフは 2 つの依頼を関連付けられ、関連付けは両方の依頼に向きと相手の状態とともに並ぶ")
    void aLinkIsListedOnBothRequests() {
        String printer = submit("プリンターが動かない");
        String network = submit("ネットワークが遅い");

        MvcTestResult linked = link(printer, "BLOCKS", network, false);

        assertThat(readAll(linked, "$[*].key")).containsExactly(network);
        assertThat(readAll(linked, "$[*].direction")).containsExactly("OUTWARD");
        assertThat(readAll(linked, "$[*].summary")).containsExactly("ネットワークが遅い");
        assertThat(readAll(linked, "$[*].status.category")).containsExactly("WAITING_FOR_SUPPORT");
        MvcTestResult other = get("/api/requests/" + network + "/links", agent);
        assertThat(readAll(other, "$[*].key")).containsExactly(printer);
        assertThat(readAll(other, "$[*].kind")).containsExactly("BLOCKS");
        assertThat(readAll(other, "$[*].direction")).containsExactly("INWARD");
    }

    @Test
    @Requirement(id = "R69-0-50", value = "同じ 2 つの依頼は 1 度だけ関連付けられ、依頼を自分自身には関連付けられず、お客様は関連付けを見ることも作ることもできない")
    void aPairIsLinkedOnceAndNeverToItself() {
        String printer = submit("プリンターが動かない");
        String network = submit("ネットワークが遅い");
        link(printer, "RELATES", network, false);

        assertThat(link(network, "RELATES", printer, false)).hasStatus(HttpStatus.CONFLICT);
        assertThat(link(printer, "RELATES", printer, false)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(printer, "RELATES", itServiceKey + "-999", false)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(link(printer, "RELATES", network, true)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/requests/" + printer + "/links", Map.of("target", network), agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(link(printer, "RELATES", network, false, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/requests/" + printer + "/links", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-51", value = "重複として閉じた依頼は解決済みになり、お客様には元の依頼の番号と件名で案内する")
    void closingAsADuplicatePointsTheCustomerToTheOriginal() {
        String original = submit("プリンターが動かない");
        String duplicate = submit("印刷できない");

        assertThat(readAll(link(duplicate, "DUPLICATES", original, true), "$[*].key"))
                .containsExactly(original);

        assertThat(read(get("/api/requests/" + duplicate, alice), "$.status.category"))
                .isEqualTo("RESOLVED");
        assertThat(readAll(get("/api/requests/" + duplicate + "/activity", alice), "$[*].change.body"))
                .anySatisfy(body -> assertThat(body.toString()).contains(original, "プリンターが動かない"));
        assertThat(read(get("/api/requests/" + original, alice), "$.status.category"))
                .isEqualTo("WAITING_FOR_SUPPORT");
    }

    @Test
    @Requirement(id = "R69-0-52", value = "重複として閉じるとき、報告者・参加者・承認者の誰かが元の依頼を見られなければ、元の依頼の番号と件名を画面にもメールにも出さない")
    void closingAsADuplicateOfAnotherCustomersRequestKeepsItsKeyAndSummaryFromTheReporter() {
        long id = System.nanoTime();
        String otherEmail = "link.other." + id + "@example.com";
        String reporterEmail = "link.reporter." + id + "@example.com";
        RequestPostProcessor other = signedIn(otherEmail, "他社の人", "CUSTOMER");
        RequestPostProcessor reporter = signedIn(reporterEmail, "報告者", "CUSTOMER");
        String original = submit(itServiceKey, typeId, "経理部の山田さんの PC が起動しない", other);
        String duplicate = submit(itServiceKey, typeId, "PC が起動しない", reporter);

        assertThat(link(duplicate, "DUPLICATES", original, true)).hasStatusOk();

        assertThat(readAll(get("/api/requests/" + duplicate + "/activity", reporter), "$[*].change.body"))
                .anySatisfy(body -> assertThat(body.toString()).contains("別に受け付けた依頼と同じ内容"))
                .allSatisfy(body -> assertThat(String.valueOf(body)).doesNotContain(original, "山田"));
        assertThat(mailpit.receivedBy(reporterEmail))
                .isNotEmpty()
                .allSatisfy(mail -> assertThat(mail.subject() + mail.text()).doesNotContain(original, "山田"));
    }

    @Test
    @Requirement(id = "R69-0-51")
    void closingAsADuplicateOfAColleaguesSharedRequestNamesIt() {
        long id = System.nanoTime();
        String colleagueEmail = "link.colleague." + id + "@example.com";
        String reporterEmail = "link.reporter." + id + "@example.com";
        RequestPostProcessor colleague = signedIn(colleagueEmail, "同僚", "CUSTOMER");
        RequestPostProcessor reporter = signedIn(reporterEmail, "報告者", "CUSTOMER");
        inOneCompany(colleagueEmail, reporterEmail);
        String original = submit(itServiceKey, typeId, "VPN につながらない", colleague);
        jdbc.sql("""
                        INSERT INTO request_participants (request_id, user_id)
                        SELECT r.id, u.id FROM service_requests r, services s, users u
                        WHERE s.id = r.service_id AND s.key || '-' || r.number = :key AND u.email = :email
                        """).param("key", original).param("email", reporterEmail).update();
        String duplicate = submit(itServiceKey, typeId, "VPN が切れる", reporter);

        assertThat(link(duplicate, "DUPLICATES", original, true)).hasStatusOk();

        assertThat(readAll(get("/api/requests/" + duplicate + "/activity", reporter), "$[*].change.body"))
                .anySatisfy(body -> assertThat(body.toString()).contains(original, "VPN につながらない"));
    }

    @Test
    @Requirement(id = "R69-0-52")
    void closingASharedRequestAsADuplicateNamesTheOriginalOnlyWhenItIsSharedWithTheSameOrganization() {
        long id = System.nanoTime();
        String branch = read(post("/api/organizations", Map.of("name", "共有の拠点 " + id), admin), "$.id");
        String otherBranch = read(post("/api/organizations", Map.of("name", "別の拠点 " + id), admin), "$.id");

        assertThat(closedAsDuplicateNaming(branch, null)).isFalse();
        assertThat(closedAsDuplicateNaming(branch, otherBranch)).isFalse();
        assertThat(closedAsDuplicateNaming(branch, branch)).isTrue();
    }

    private boolean closedAsDuplicateNaming(String duplicateSharedWith, @Nullable String originalSharedWith) {
        String original = submit("共有のプリンターが動かない");
        String duplicate = submit("共有の印刷ができない");
        shareWith(duplicate, duplicateSharedWith);
        shareWith(original, originalSharedWith);

        assertThat(link(duplicate, "DUPLICATES", original, true)).hasStatusOk();

        return readAll(get("/api/requests/" + duplicate + "/activity", alice), "$[*].change.body").stream()
                .anyMatch(body -> String.valueOf(body).contains(original));
    }

    private void shareWith(String key, @Nullable String organization) {
        jdbc.sql("""
                        UPDATE service_requests r SET shared_with = :organization::uuid FROM services s
                        WHERE s.id = r.service_id AND s.key || '-' || r.number = :key
                        """).param("organization", organization).param("key", key).update();
    }

    @Test
    @Requirement(id = "R69-0-53", value = "解決済みの依頼を元にして重複として閉じることはできず、2 つの依頼を同時に互いの重複として閉じても片方は残る")
    void aRequestIsNotClosedInFavourOfOneAlreadyResolved() {
        String first = submit("プリンターが動かない");
        String second = submit("印刷できない");
        String third = submit("印刷が止まる");
        link(first, "DUPLICATES", second, true);
        link(second, "DUPLICATES", third, true);

        assertThat(link(third, "DUPLICATES", first, true)).hasStatus(HttpStatus.CONFLICT);
        assertThat(read(get("/api/requests/" + third, alice), "$.status.category"))
                .isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(link(third, "DUPLICATES", first, false)).hasStatus(HttpStatus.OK);
    }

    @Test
    @Requirement(id = "R69-0-53")
    void twoRequestsClosedAsEachOthersDuplicateAtOnceLeaveOneOpen() {
        String first = submit("プリンターが動かない");
        String second = submit("印刷できない");

        assertThat(atOnce(() -> link(first, "DUPLICATES", second, true), () -> link(second, "DUPLICATES", first, true)))
                .containsExactlyInAnyOrder(200, 409);
        assertThat(List.of(first, second))
                .extracting(key -> read(get("/api/requests/" + key, alice), "$.status.category"))
                .containsExactlyInAnyOrder("RESOLVED", "WAITING_FOR_SUPPORT");
    }

    @Test
    @Requirement(id = "R69-0-53")
    void closingAsADuplicateWaitsForAnotherChangeOfTheOriginal() throws SQLException {
        String duplicate = submit("プリンターが動かない");
        String original = submit("印刷できない");

        try (Connection other = dataSource.getConnection()) {
            other.setAutoCommit(false);
            try (PreparedStatement hold =
                    other.prepareStatement("SELECT r.id FROM service_requests r JOIN services p ON p.id = r.service_id"
                            + " WHERE p.key || '-' || r.number = ? FOR NO KEY UPDATE")) {
                hold.setString(1, original);
                hold.executeQuery().close();
            }
            CompletableFuture<MvcTestResult> linking =
                    CompletableFuture.supplyAsync(() -> link(duplicate, "DUPLICATES", original, true));
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (!linking.isDone() && waitingLocks() == 0 && System.nanoTime() < deadline) {
                Thread.onSpinWait();
            }

            assertThat(linking).isNotDone();
            other.commit();
            assertThat(linking.join()).hasStatus(HttpStatus.OK);
        }
    }

    private int waitingLocks() {
        return jdbc.sql("SELECT count(*) FROM pg_locks WHERE NOT granted")
                .query(Integer.class)
                .single();
    }

    @Test
    @Requirement(id = "R69-0-54", value = "関連付けはどちらの依頼からでも外せる")
    void aLinkIsRemovedFromEitherSide() {
        String printer = submit("プリンターが動かない");
        String network = submit("ネットワークが遅い");
        String paper = submit("用紙が切れた");
        String linkId = read(link(printer, "RELATES", network, false), "$[0].id");
        link(paper, "RELATES", network, false);

        assertThat(delete("/api/requests/" + itServiceKey + "-999/links/" + linkId, agent))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(delete("/api/requests/" + network + "/links/" + linkId, agent), "$[*].key"))
                .containsExactly(paper);
        assertThat(readAll(get("/api/requests/" + printer + "/links", agent), "$[*]"))
                .isEmpty();
        assertThat(delete("/api/requests/" + printer + "/links/" + linkId, agent))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void anAgentNeitherSeesNorMakesLinksToItServicesTheyDoNotHandle() {
        String printer = submit("プリンターが動かない");
        String hiddenKey = itServiceKey + "X";
        assertThat(post("/api/services", Map.of("key", hiddenKey, "name", "人事", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String hiddenType = read(
                post(
                        "/api/services/" + hiddenKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        String salary = submit(hiddenKey, hiddenType, "給与の相談");
        String bonus = submit(hiddenKey, hiddenType, "賞与の相談");
        assertThat(link(printer, "RELATES", salary, false, admin)).hasStatusOk();
        handOnlyTo(hiddenKey, List.of(), admin);

        assertThat(readAll(get("/api/requests/" + printer + "/links", agent), "$[*]"))
                .isEmpty();
        assertThat(link(printer, "RELATES", bonus, false)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(readAll(get("/api/requests/" + printer + "/links", admin), "$[*].key"))
                .containsExactly(salary);
    }

    private MvcTestResult link(String key, String kind, String target, boolean close) {
        return link(key, kind, target, close, agent);
    }

    private MvcTestResult link(String key, String kind, String target, boolean close, RequestPostProcessor as) {
        return post(
                "/api/requests/" + key + "/links",
                Map.of("kind", kind, "target", target, "closeAsDuplicate", close),
                as);
    }

    private String submit(String summary) {
        return submit(itServiceKey, typeId, summary);
    }

    private String submit(String itService, String type, String summary) {
        return submit(itService, type, summary, alice);
    }

    private String submit(String itService, String type, String summary, RequestPostProcessor as) {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", type, "summary", summary, "details", "", "answers", Map.of()),
                as);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
