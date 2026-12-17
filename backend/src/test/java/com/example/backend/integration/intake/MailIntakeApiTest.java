package com.example.backend.integration.intake;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class MailIntakeApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor customer;
    private String agentEmail = "";
    private String customerEmail = "";
    private String otherEmail = "";
    private String itServiceKey = "";
    private String address = "";
    private String typeId = "";
    private int messages;

    @BeforeEach
    void setUp() {
        int run = RUNS.incrementAndGet();
        agentEmail = "intake" + run + ".agent@example.com";
        customerEmail = "intake" + run + ".customer@example.com";
        otherEmail = "intake" + run + ".other@example.com";
        admin = signedIn("intake.admin@example.com", "管理者", "ADMIN");
        agent = signedIn(agentEmail, "担当者", "AGENT");
        customer = signedIn(customerEmail, "アリス", "CUSTOMER");
        signedIn(otherEmail, "ボブ", "CUSTOMER");

        itServiceKey = "M" + run + "M";
        address = "help" + run + "@mail.test";
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "メール", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = createType(itServiceKey, "メールの相談");
        assertThat(put(
                        channelUri(itServiceKey),
                        Map.of("address", " " + address.toUpperCase(Locale.ROOT) + " ", "requestTypeId", typeId),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(
                        "{\"channel\":{\"address\":\"" + address + "\",\"requestTypeId\":\"" + typeId + "\"}}");
    }

    @Test
    @Requirement(id = "R69-0-242", value = "サービスの受信アドレスに届いたメールは、差出人を報告者として件名と本文から依頼を作り、受信アドレスを返信先にした受付のメールを返す")
    void aMailToTheItServiceAddressOpensARequestForTheSender() {
        MvcTestResult received = receive(mail(customerEmail, address, "PC が動かない", "電源が入りません"));

        assertThat(received).hasStatusOk();
        assertThat(read(received, "$.outcome")).isEqualTo("CREATED");
        String key = read(received, "$.request");
        assertThat(key).startsWith(itServiceKey + "-");
        MvcTestResult request = get("/api/requests/" + key, customer);
        assertThat(read(request, "$.summary")).isEqualTo("PC が動かない");
        assertThat(read(request, "$.details")).isEqualTo("電源が入りません");
        assertThat(read(request, "$.requestTypeName")).isEqualTo("メールの相談");

        List<ReceivedMail> notified = mailpit.receivedBy(customerEmail);
        assertThat(notified).extracting(ReceivedMail::subject).containsExactly("[" + key + "] 依頼を受け付けました: PC が動かない");
        assertThat(notified.getFirst().replyTo()).containsExactly(address);
    }

    @Test
    @Requirement(id = "R67-2-2", value = "1 人の差出人から受け取るメールは 1 時間に 120 通までで、超えると 429 を返す")
    void oneSenderMailsOneHundredTwentyTimesAnHour() {
        jdbc.sql("""
                        INSERT INTO limited_attempts (kind, account, client_address, attempted_at)
                        SELECT 'MAIL_INTAKE', :account, '127.0.0.1', :now
                        FROM generate_series(1, 120) AS n
                        """)
                .param("account", customerEmail)
                .param("now", OffsetDateTime.now(time))
                .update();

        assertThat(receive(mail(customerEmail.toUpperCase(Locale.ROOT), address, "多すぎるメール", "本文")))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(read(receive(mail(otherEmail, address, "別の人のメール", "本文")), "$.outcome"))
                .isEqualTo("CREATED");
    }

    @Test
    @Requirement(id = "R69-0-407", value = "メールの受け口が受け取るメールは、届けてくる IP アドレスごとに 1 時間に 3,000 通までで、超えると 429 を返す")
    void oneAddressDeliversThreeThousandMailsAnHour() {
        jdbc.sql("""
                        INSERT INTO limited_attempts (kind, account, client_address, attempted_at)
                        SELECT 'MAIL_INTAKE', 'someone-' || n || '@example.com', '127.0.0.1', :now
                        FROM generate_series(1, 2999) AS n
                        """).param("now", OffsetDateTime.now(time)).update();

        assertThat(read(receive(mail(customerEmail, address, "3,000 通目", "本文")), "$.outcome"))
                .isEqualTo("CREATED");
        assertThat(receive(mail(otherEmail, address, "3,001 通目", "本文"))).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(read(receive(mail(otherEmail, address, "別の送り元", "本文"), "198.51.100.25"), "$.outcome"))
                .isEqualTo("CREATED");
    }

    @Test
    @Requirement(id = "R69-0-408", value = "メールで受け取った添付のうち 10 MB を超えるものは取り込まない")
    void aMailedFileOverTenMegabytesIsLeftOut() {
        String raw = header(customerEmail, address, "大きなファイル")
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/mixed; boundary=outer\r\n\r\n"
                + "--outer\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n本文\r\n"
                + file("ten.bin", Attachment.MAX_BYTES)
                + file("over.bin", Attachment.MAX_BYTES + 1)
                + "--outer--\r\n";

        String key = read(receive(raw), "$.request");

        MvcTestResult attached = get("/api/requests/" + key + "/attachments", customer);
        assertThat(readAll(attached, "$[*].fileName")).containsExactly("ten.bin");
        assertThat(JsonPath.<List<Integer>>read(body(attached), "$[*].size")).containsExactly(Attachment.MAX_BYTES);
    }

    private static String file(String name, int size) {
        return "--outer\r\nContent-Type: application/octet-stream\r\nContent-Transfer-Encoding: base64\r\n"
                + "Content-Disposition: attachment; filename=" + name + "\r\n\r\n"
                + Base64.getMimeEncoder().encodeToString(new byte[size]) + "\r\n";
    }

    @Test
    @Requirement(id = "R69-0-242")
    void aMailedRequestAsksForApprovalLikeAnyOther() {
        askForApprovalOnArrival(itServiceKey, List.of(agentEmail), admin);

        String key = read(receive(mail(customerEmail, address, "備品の購入", "モニターを 1 台")), "$.request");

        assertThat(readAll(get("/api/approvals", agent), "$[*].key")).containsExactly(key);
    }

    @Test
    @Requirement(id = "R69-0-247")
    void theSameMailIsOnlyTakenOnce() {
        String raw = mail(customerEmail, address, "二重送信", "本文");

        assertThat(read(receive(raw), "$.outcome")).isEqualTo("CREATED");
        MvcTestResult again = receive(raw);

        assertThat(read(again, "$.outcome")).isEqualTo("DUPLICATE");
        assertThat(readAll(get("/api/requests/mine", customer), "$[*].summary")).containsOnlyOnce("二重送信");
    }

    @Test
    @Requirement(id = "R69-0-247")
    void mailsWithoutAMessageIdAreTellApartByTheirContent() {
        String first = withoutMessageId(mail(customerEmail, address, "ID なし 1", "本文"));
        String second = withoutMessageId(mail(customerEmail, address, "ID なし 2", "本文"));
        String blank = "Message-ID:  \r\n" + withoutMessageId(mail(customerEmail, address, "ID なし 3", "本文"));
        String otherBlank = "Message-ID:  \r\n" + withoutMessageId(mail(customerEmail, address, "ID なし 4", "本文"));

        assertThat(read(receive(first), "$.outcome")).isEqualTo("CREATED");
        assertThat(read(receive(second), "$.outcome")).isEqualTo("CREATED");
        assertThat(read(receive(blank), "$.outcome")).isEqualTo("CREATED");
        assertThat(read(receive(otherBlank), "$.outcome")).isEqualTo("CREATED");
        assertThat(read(receive(first), "$.outcome")).isEqualTo("DUPLICATE");
    }

    @Test
    @Requirement(id = "R69-0-243", value = "件名に依頼番号のある、画面で返信できるお客様のメールは依頼への返信になり、お客様の返信待ちから戻す")
    void theReportersReplyBecomesACommentAndHandsTheRequestBackToSupport() {
        String key = read(receive(mail(customerEmail, address, "VPN に入れない", "")), "$.request");
        assertThat(transition(key, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();

        MvcTestResult replied = receive(mail(
                customerEmail,
                address,
                "Re: [" + key + "] 担当者 さんから返信がありました",
                "再起動しても同じです\n\n担当者 wrote:\n> 再起動してください\n"));

        assertThat(read(replied, "$.outcome")).isEqualTo("COMMENTED");
        assertThat(read(replied, "$.request")).isEqualTo(key);
        assertThat(read(get("/api/requests/" + key, customer), "$.status.category"))
                .isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", agent),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .containsExactly("再起動しても同じです");
    }

    @Test
    @Requirement(id = "R69-0-245")
    void anAgentsReplyBecomesAPublicComment() {
        String key = read(receive(mail(customerEmail, address, "プリンター", "")), "$.request");
        String updatedBefore = read(get("/api/requests/" + key, agent), "$.updatedAt");

        MvcTestResult replied = receive(mail(agentEmail, address, "Re: [" + key + "] プリンター", "確認します"));

        assertThat(read(replied, "$.outcome")).isEqualTo("COMMENTED");
        assertThat(read(get("/api/requests/" + key, agent), "$.updatedAt")).isNotEqualTo(updatedBefore);
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", customer),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .containsExactly("確認します");
        assertThat(mailpit.receivedBy(customerEmail))
                .extracting(ReceivedMail::subject)
                .contains("[" + key + "] 担当者 さんから返信がありました");
    }

    @Test
    @Requirement(id = "R69-0-245", value = "スタッフからのメールは DMARC の検証に合格したときだけ公開の返信になり、それ以外は社内メモになる")
    void anAgentsMailThatTheRelayDidNotVerifyBecomesAnInternalNote() {
        String key = read(receive(mail(customerEmail, address, "プリンター", "")), "$.request");
        String forged = "Authentication-Results: " + MAIL_RELAY + "; dmarc=fail header.from=example.com\r\n"
                + DMARC_PASSED.replace(MAIL_RELAY, "attacker.example");

        assertThat(read(receive(unverified(mail(agentEmail, address, "Re: [" + key + "] プリンター", "偽の手順"))), "$.outcome"))
                .isEqualTo("COMMENTED");
        assertThat(read(
                        receive(forged + unverified(mail(agentEmail, address, "Re: [" + key + "] プリンター", "偽の URL"))),
                        "$.outcome"))
                .isEqualTo("COMMENTED");

        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", customer),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .isEmpty();
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", agent),
                        "$[?(@.change.type == 'COMMENTED' && @.change.internal == true)].change.body"))
                .containsExactly("偽の手順", "偽の URL");
    }

    @Test
    @Requirement(id = "R69-0-246")
    void anAgentOutsideTheItServiceCannotCommentByMail() {
        String key = read(receive(mail(customerEmail, address, "人事の相談", "")), "$.request");
        String handlerEmail = "intake.handler." + itServiceKey.toLowerCase(Locale.ROOT) + "@example.com";
        signedIn(handlerEmail, "担当の人", "AGENT");
        handOnlyTo(itServiceKey, List.of(handlerEmail), admin);

        MvcTestResult replied = receive(mail(agentEmail, address, "Re: [" + key + "] 人事の相談", "外から書きます"));

        assertThat(read(replied, "$.outcome")).isEqualTo("NOT_ADMITTED");
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", customer),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-244", value = "依頼に返信できない人のメールと、完了した依頼へのメールは、新しい依頼として扱う")
    void aMailAboutSomeoneElsesRequestOpensANewOne() {
        String key = read(receive(mail(customerEmail, address, "アリスの依頼", "")), "$.request");

        MvcTestResult other = receive(mail(otherEmail, address, "Re: [" + key + "] アリスの依頼", "私も"));

        assertThat(read(other, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(other, "$.request")).isNotEqualTo(key);
    }

    @Test
    @Requirement(id = "R69-0-243")
    void aParticipantRepliesByMail() {
        inOneCompany(customerEmail, otherEmail);
        String key = read(receive(mail(customerEmail, address, "アリスの依頼", "")), "$.request");
        assertThat(post("/api/requests/" + key + "/participants", Map.of("email", otherEmail), customer))
                .hasStatusOk();
        assertThat(transition(key, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();

        MvcTestResult replied = receive(mail(otherEmail, address, "Re: [" + key + "] アリスの依頼", "私も同じです"));

        assertThat(read(replied, "$.outcome")).isEqualTo("COMMENTED");
        assertThat(read(replied, "$.request")).isEqualTo(key);
        assertThat(read(get("/api/requests/" + key, customer), "$.status.category"))
                .isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", customer),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .containsExactly("私も同じです");
    }

    @Test
    @Requirement(id = "R58-2-3", value = "差出人を確かめられた報告者か担当者のメールの CC にある、アカウントの無いアドレスをメールだけの関係者にする")
    void customersInTheCopyOfTheMailTakePart() {
        inOneCompany(customerEmail, otherEmail);
        String outsider = "intake" + RUNS.get() + ".outsider@example.com";
        signedIn(outsider, "部外者", "CUSTOMER");
        String raw = mail(customerEmail, address, "共有したい", "")
                .replace(
                        "To: Help <" + address + ">\r\n",
                        "To: Help <" + address + ">\r\nCc: " + otherEmail + ", " + outsider + ", " + agentEmail + ", "
                                + customerEmail + "\r\n");

        String key = read(receive(raw), "$.request");

        assertThat(readAll(get("/api/requests/" + key, customer), "$.participants[*].displayName"))
                .containsExactly("ボブ");
    }

    @Test
    void addressesOfTheReportersCompanyWithoutAnAccountGetTheRepliesByMail() {
        inOneCompany(customerEmail, otherEmail);
        String copied = "intake" + RUNS.get() + ".copied@example.com";
        String stranger = "intake" + RUNS.get() + "@elsewhere.test";
        String raw = mail(customerEmail, address, "上司にも共有", "")
                .replace(
                        "To: Help <" + address + ">\r\n",
                        "To: Help <" + address + ">\r\nCc: " + copied + ", " + stranger + "\r\n");

        String key = read(receive(raw), "$.request");
        assertThat(readAll(get("/api/requests/" + key + "/participants", customer), "$[?(@.account == false)].name"))
                .containsExactly(copied);
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "確認しています", "internal", false), agent))
                .hasStatus(HttpStatus.CREATED);
        assertThat(post("/api/requests/" + key + "/comments", Map.of("body", "社内だけ", "internal", true), agent))
                .hasStatus(HttpStatus.CREATED);

        assertThat(mailpit.receivedBy(copied))
                .extracting(ReceivedMail::subject)
                .containsExactly("[" + key + "] 依頼を受け付けました: 上司にも共有", "[" + key + "] 担当者 さんから返信がありました");
        assertThat(mailpit.receivedBy(stranger)).isEmpty();
    }

    @Test
    @Requirement(id = "R58-2-4", value = "共有先からの返信は、お客様に見えない社内メモとして依頼に残し、担当者に知らせる")
    void aReplyFromAMailCopyBecomesAnInternalNoteForTheAssignee() {
        inOneCompany(customerEmail, otherEmail);
        String copied = "intake" + RUNS.get() + ".boss@example.com";
        String raw = mail(customerEmail, address, "上司の返信", "")
                .replace("To: Help <" + address + ">\r\n", "To: Help <" + address + ">\r\nCc: " + copied + "\r\n");
        String key = read(receive(raw), "$.request");
        assertThat(put("/api/requests/" + key + "/assignee", Map.of("assigneeId", idOf(agentEmail)), agent))
                .hasStatusOk();

        MvcTestResult replied = receive(mail(copied, address, "Re: [" + key + "] 上司の返信", "急ぎでお願いします"));

        assertThat(read(replied, "$.outcome")).isEqualTo("COMMENTED");
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", agent),
                        "$[?(@.actor.type == 'MAIL_COPY')].actor.address"))
                .containsExactly(copied);
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", customer),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .isEmpty();
        assertThat(mailpit.receivedBy(agentEmail))
                .extracting(ReceivedMail::subject)
                .contains("[" + key + "] メールだけの関係者の " + copied + " さんから返信がありました");
        assertThat(read(receive(mail("stranger@example.com", address, "Re: [" + key + "] 上司の返信", "私も")), "$.outcome"))
                .isEqualTo("UNKNOWN_SENDER");
    }

    @Test
    @Requirement(id = "R58-2-3")
    void onlyAVerifiedReporterOrAgentSharesARequestByCopy() {
        String colleague = "intake" + RUNS.get() + ".colleague@example.com";
        signedIn(colleague, "キャロル", "CUSTOMER");
        inOneCompany(customerEmail, otherEmail, colleague);
        String spoofed = unverified(mail(customerEmail, address, "なりすまし", ""))
                .replace("To: Help <" + address + ">\r\n", "To: Help <" + address + ">, " + otherEmail + "\r\n");
        String key = read(receive(spoofed), "$.request");
        assertThat(readAll(get("/api/requests/" + key, customer), "$.participants"))
                .isEmpty();
        assertThat(post("/api/requests/" + key + "/participants", Map.of("email", otherEmail), customer))
                .hasStatusOk();

        String byParticipant = mail(otherEmail, address, "Re: [" + key + "] なりすまし", "共有します")
                .replace("To: Help <" + address + ">\r\n", "To: Help <" + address + ">, " + colleague + "\r\n");

        assertThat(read(receive(byParticipant), "$.outcome")).isEqualTo("COMMENTED");
        assertThat(readAll(get("/api/requests/" + key, customer), "$.participants[*].displayName"))
                .containsExactly("ボブ");
    }

    @Test
    @Requirement(id = "R69-0-250", value = "報告者か担当者の確かめられたメールの宛先と CC にいる、報告者と同じ顧客企業でサービスを使えるお客様を、参加者に加える (20 人まで)")
    void customersCopiedOnAReplyTakePartToo() {
        inOneCompany(customerEmail, otherEmail);
        String key = read(receive(mail(customerEmail, address, "あとから共有", "")), "$.request");
        String reply = mail(agentEmail, address, "Re: [" + key + "] あとから共有", "確認します")
                .replace("To: Help <" + address + ">\r\n", "To: Help <" + address + ">, " + otherEmail + "\r\n");

        assertThat(read(receive(reply), "$.outcome")).isEqualTo("COMMENTED");

        assertThat(readAll(get("/api/requests/" + key, customer), "$.participants[*].displayName"))
                .containsExactly("ボブ");
    }

    @Test
    @Requirement(id = "R69-0-250")
    void onlyCustomersTheItServiceServesTakePartByCopy() {
        inOneCompany(customerEmail, otherEmail);
        openPortalOnlyTo(itServiceKey, List.of(customerEmail), List.of(), admin);
        String raw = mail(customerEmail, address, "契約の無い同僚", "")
                .replace("To: Help <" + address + ">\r\n", "To: Help <" + address + ">\r\nCc: " + otherEmail + "\r\n");

        String key = read(receive(raw), "$.request");

        assertThat(readAll(get("/api/requests/" + key, customer), "$.participants"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-250")
    void aCopyAddsParticipantsAndMailCopiesOnlyUpToTheLimit() {
        int run = RUNS.get();
        List<String> colleagues = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            String colleague = "intake" + run + ".colleague" + i + "@example.com";
            signedIn(colleague, "同僚 " + i, "CUSTOMER");
            colleagues.add(colleague);
        }
        List<String> everyone = new ArrayList<>(colleagues);
        everyone.add(customerEmail);
        inOneCompany(everyone.toArray(String[]::new));
        String key = read(receive(mail(customerEmail, address, "大勢で共有", "")), "$.request");
        for (String colleague : colleagues.subList(0, 19)) {
            assertThat(post("/api/requests/" + key + "/participants", Map.of("email", colleague), customer))
                    .hasStatusOk();
        }
        for (int i = 0; i < 19; i++) {
            assertThat(post(
                            "/api/requests/" + key + "/participants",
                            Map.of("email", "intake" + run + ".copy" + i + "@example.com"),
                            customer))
                    .hasStatusOk();
        }
        String reply = mail(customerEmail, address, "Re: [" + key + "] 大勢で共有", "皆さんへ")
                .replace(
                        "To: Help <" + address + ">\r\n",
                        "To: Help <" + address + ">\r\nCc: " + colleagues.get(19) + ", " + colleagues.get(20)
                                + ", intake" + run + ".copy19@example.com, intake" + run + ".copy20@example.com\r\n");

        assertThat(read(receive(reply), "$.outcome")).isEqualTo("COMMENTED");

        assertThat(readAll(get("/api/requests/" + key, customer), "$.participants[*].displayName"))
                .hasSize(20)
                .contains("同僚 19")
                .doesNotContain("同僚 20");
        assertThat(readAll(get("/api/requests/" + key + "/participants", customer), "$[?(@.account == false)].name"))
                .hasSize(20)
                .contains("intake" + run + ".copy19@example.com")
                .doesNotContain("intake" + run + ".copy20@example.com");
    }

    @Test
    @Requirement(id = "R69-0-248")
    void anEmptyReplyFromAMailCopyIsIgnoredAndARealOneMovesTheRequestUp() {
        inOneCompany(customerEmail, otherEmail);
        String copied = "intake" + RUNS.get() + ".quiet@example.com";
        String raw = mail(customerEmail, address, "共有先の空の返信", "")
                .replace("To: Help <" + address + ">\r\n", "To: Help <" + address + ">\r\nCc: " + copied + "\r\n");
        String key = read(receive(raw), "$.request");
        String touchedBefore = read(get("/api/requests/" + key, agent), "$.updatedAt");

        assertThat(read(receive(mail(copied, address, "Re: [" + key + "] 共有先の空の返信", "")), "$.outcome"))
                .isEqualTo("EMPTY_REPLY");
        assertThat(read(get("/api/requests/" + key, agent), "$.updatedAt")).isEqualTo(touchedBefore);

        assertThat(read(receive(mail(copied, address, "Re: [" + key + "] 共有先の空の返信", "見ました")), "$.outcome"))
                .isEqualTo("COMMENTED");
        assertThat(read(get("/api/requests/" + key, agent), "$.updatedAt")).isNotEqualTo(touchedBefore);
    }

    @Test
    @Requirement(id = "R69-0-244")
    void aReplyToAClosedRequestOpensANewOne() {
        String key = read(receive(mail(customerEmail, address, "終わった依頼", "")), "$.request");
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(transition(key, "CLOSED", agent)).hasStatusOk();

        MvcTestResult replied = receive(mail(customerEmail, address, "Re: [" + key + "] 終わった依頼", "また起きました"));

        assertThat(read(replied, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(replied, "$.request")).isNotEqualTo(key);
    }

    @Test
    @Requirement(id = "R69-0-248", value = "メールの返信は引用を除いた本文で残し、本文も添付も無い返信は取り込まず、ファイルだけの返信は受け付ける")
    void aReplyWithOnlyTheQuotedMailIsIgnored() {
        String key = read(receive(mail(customerEmail, address, "空の返信", "")), "$.request");

        MvcTestResult replied = receive(mail(customerEmail, address, "Re: [" + key + "]", "> 前のメール\n"));

        assertThat(read(replied, "$.outcome")).isEqualTo("EMPTY_REPLY");
    }

    @Test
    @Requirement(id = "R66-1-2", value = "アカウントの無い差出人からのメールは、どのサービス宛てでも差出人不明として扱い、依頼もアカウントも作らない")
    void anUnknownSenderGetsNeitherARequestNorAnAccount() {
        String stranger = "stranger" + RUNS.get() + "@example.com";

        MvcTestResult toEveryone = receive(mail(stranger, address, "初めての相談", "アカウントがありません"));
        openPortalOnlyTo(itServiceKey, List.of(customerEmail), List.of(), admin);
        MvcTestResult toContracted = receive(mail(stranger, address, "契約先への相談", ""));

        assertThat(read(toEveryone, "$.outcome")).isEqualTo("UNKNOWN_SENDER");
        assertThat(read(toContracted, "$.outcome")).isEqualTo("UNKNOWN_SENDER");
        assertThat(toEveryone).bodyJson().extractingPath("$.request").isNull();
        assertThat(readAll(get("/api/users?q=" + stranger, admin), "$[*].email"))
                .isEmpty();
        assertThat(mailpit.receivedBy(stranger)).isEmpty();
    }

    @Test
    @Requirement(id = "R72-1-3", value = "サービスを扱うスタッフが受信アドレスに送った新しいメールは、インシデントとサービス要求の依頼にならず受け付けない")
    void aStaffMailDoesNotOpenAnInquiry() {
        MvcTestResult received = receive(mail(agentEmail, address, "自分の相談", "本文"));

        assertThat(read(received, "$.outcome")).isEqualTo("NOT_ADMITTED");
        assertThat(received).bodyJson().extractingPath("$.request").isNull();
        assertThat(read(receive(mail(customerEmail, address, "お客様の相談", "本文")), "$.outcome"))
                .isEqualTo("CREATED");
    }

    @Test
    @Requirement(id = "R69-0-246", value = "サービスを扱わない担当者と、サービスを使えないお客様のメールは受け付けず、依頼も返信も作らない")
    void onlyThoseTheItServiceServesOpenRequestsByMail() {
        openPortalOnlyTo(itServiceKey, List.of(customerEmail), List.of(), admin);
        handOnlyTo(itServiceKey, List.of(), admin);

        MvcTestResult outsider = receive(mail(otherEmail, address, "部外の相談", ""));
        assertThat(read(outsider, "$.outcome")).isEqualTo("NOT_ADMITTED");
        assertThat(outsider).bodyJson().extractingPath("$.request").isNull();
        assertThat(read(receive(mail(agentEmail, address, "担当外の相談", "")), "$.outcome"))
                .isEqualTo("NOT_ADMITTED");
        assertThat(read(receive(mail(customerEmail, address, "契約した人の相談", "")), "$.outcome"))
                .isEqualTo("CREATED");
    }

    @Test
    @Requirement(id = "R69-0-246")
    void aMailIsTakenOnlyWhenTheSendersContractHasTheOptionTheChannelRequestTypeNeeds() {
        String service = openPortalOnlyTo(itServiceKey, List.of(customerEmail), List.of(), admin);
        String option = read(
                post("/api/service-catalog/" + service + "/options", Map.of("name", "夜間の対応", "description", ""), admin),
                "$.options[0].id");
        String typeOption = "/api/services/" + itServiceKey + "/request-types/" + typeId + "/option";
        assertThat(put(typeOption, Map.of("optionId", option), admin)).hasStatusOk();

        assertThat(read(receive(mail(customerEmail, address, "夜間の相談", "")), "$.outcome"))
                .isEqualTo("NOT_ADMITTED");

        String contract = read(get("/api/service-catalog/" + service + "/contracts", admin), "$[0].id");
        String plan = read(get("/api/service-catalog/" + service + "/offering", admin), "$.plans[0].id");
        assertThat(put(
                        "/api/contracts/" + contract + "/terms",
                        Map.of("planId", plan, "optionIds", List.of(option)),
                        admin))
                .hasStatusOk();
        assertThat(read(receive(mail(customerEmail, address, "夜間の相談", "")), "$.outcome"))
                .isEqualTo("CREATED");
    }

    @Test
    @Requirement(id = "R69-0-242")
    void aMailedRequestTakesThePlanOfTheSendersContract() {
        openPortalOnlyTo(itServiceKey, List.of(customerEmail), List.of(), admin);

        String key = read(receive(mail(customerEmail, address, "プランの確認", "")), "$.request");

        assertThat(get("/api/requests/" + key + "/intake", agent))
                .bodyJson()
                .extractingPath("$.appliedPlan")
                .isEqualTo("標準");
    }

    @Test
    @Requirement(id = "R69-0-243")
    void aReporterStillAnswersByMailAfterLeavingTheItService() {
        String key = read(receive(mail(customerEmail, address, "プリンター", "")), "$.request");
        assertThat(transition(key, "WAITING_FOR_CUSTOMER", agent)).hasStatusOk();
        openPortalOnlyTo(itServiceKey, List.of(), List.of(), admin);

        MvcTestResult replied = receive(mail(customerEmail, address, "Re: [" + key + "] プリンター", "まだ直りません"));

        assertThat(read(replied, "$.outcome")).isEqualTo("COMMENTED");
    }

    @Test
    @Requirement(id = "R69-0-243")
    void aReplyToTheOldKeyOfAMovedRequestReachesTheRequest() {
        String key = read(receive(mail(customerEmail, address, "プリンター", "")), "$.request");
        String other = "M" + RUNS.incrementAndGet() + "N";
        assertThat(post("/api/services", Map.of("key", other, "name", "移動先", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String moved = read(
                post(
                        "/api/requests/" + key + "/move",
                        Map.of("itServiceKey", other, "requestTypeId", createType(other, "印刷の相談")),
                        agent),
                "$.key");

        MvcTestResult replied = receive(mail(customerEmail, address, "Re: [" + key + "] プリンター", "まだ直りません"));

        assertThat(read(replied, "$.outcome")).isEqualTo("COMMENTED");
        assertThat(read(replied, "$.request")).isEqualTo(moved);
    }

    @Test
    @Requirement(id = "R69-0-247", value = "同じメールの 2 度目と、自動送信のメールと、どの受信アドレスにも当たらないメールは取り込まない")
    void mailsNobodyShouldActOnAreIgnored() {
        assertThat(read(receive(mail("stranger@example.com", address, "知らない人", "")), "$.outcome"))
                .isEqualTo("UNKNOWN_SENDER");
        assertThat(read(receive(mail(customerEmail, "nobody@support.example", "宛先違い", "")), "$.outcome"))
                .isEqualTo("NO_SERVICE");
        assertThat(read(
                        receive("Auto-Submitted: auto-replied\r\n" + mail(customerEmail, address, "不在です", "")),
                        "$.outcome"))
                .isEqualTo("AUTOMATED");
        assertThat(read(receive("Auto-Submitted: no\r\n" + mail(customerEmail, address, "手で送った", "")), "$.outcome"))
                .isEqualTo("CREATED");
    }

    @Test
    @Requirement(id = "R69-0-242")
    void readsTheTextPartOfAMultipartMailWithAnEncodedSubject() {
        String raw = header(customerEmail, address, "=?UTF-8?B?" + base64("添付つきの相談") + "?=")
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/mixed; boundary=outer\r\n\r\n"
                + "--outer\r\n"
                + "Content-Type: application/pdf\r\nContent-Disposition: attachment; filename=a.txt\r\n\r\n"
                + "添付\r\n"
                + "--outer\r\n"
                + "Content-Type: multipart/alternative; boundary=inner\r\n\r\n"
                + "--inner\r\nContent-Type: text/html; charset=UTF-8\r\n\r\n<p>HTML</p>\r\n"
                + "--inner\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\nテキストの本文\r\n"
                + "--inner--\r\n"
                + "--outer--\r\n";

        String key = read(receive(raw), "$.request");

        MvcTestResult request = get("/api/requests/" + key, customer);
        assertThat(read(request, "$.summary")).isEqualTo("添付つきの相談");
        assertThat(read(request, "$.details")).isEqualTo("テキストの本文");
        MvcTestResult files = get("/api/requests/" + key + "/attachments", customer);
        assertThat(readAll(files, "$[*].fileName")).containsExactly("a.txt");
        assertThat(readAll(files, "$[*].contentType")).containsExactly("application/pdf");
        assertThat(body(get("/api/attachments/" + read(files, "$[0].id"), agent)))
                .isEqualTo("添付");
    }

    @Test
    @Requirement(id = "R69-0-249", value = "メールの添付は 1 通 10 個まで取り込み、空のファイルは取り込まない")
    void theFilesOfAMailComeWithItWithinTheLimits() {
        StringBuilder raw = new StringBuilder(
                header(customerEmail, address, "ファイルの多い相談")
                        + "MIME-Version: 1.0\r\n"
                        + "Content-Type: multipart/mixed; boundary=outer\r\n\r\n"
                        + "--outer\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n本文\r\n"
                        + "--outer\r\nContent-Type: image/png\r\n"
                        + "Content-Disposition: inline; filename=\"=?UTF-8?B?" + base64("画面.png")
                        + "?=\"\r\n\r\npng\r\n"
                        + "--outer\r\nContent-Type: text/plain\r\nContent-Disposition: attachment; filename=empty.txt\r\n\r\n\r\n");
        for (int n = 1; n <= 10; n++) {
            raw.append("--outer\r\nContent-Type: text/plain\r\nContent-Disposition: attachment; filename=")
                    .append(n)
                    .append(".txt\r\n\r\nfile\r\n");
        }
        raw.append("--outer--\r\n");

        String key = read(receive(raw.toString()), "$.request");

        List<String> names = readAll(get("/api/requests/" + key + "/attachments", customer), "$[*].fileName");
        assertThat(names).hasSize(10).startsWith("画面.png", "1.txt").doesNotContain("empty.txt", "10.txt");
    }

    @Test
    @Requirement(id = "R69-0-248")
    void aReplyByMailCanBeJustAFile() {
        String key = read(receive(mail(customerEmail, address, "相談", "本文")), "$.request");
        String raw = header(customerEmail, address, "Re: [" + key + "] 相談")
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/mixed; boundary=outer\r\n\r\n"
                + "--outer\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n\r\n"
                + "--outer\r\nContent-Type: text/plain\r\nContent-Disposition: attachment; filename=log.txt\r\n\r\nlog\r\n"
                + "--outer--\r\n";
        String onlyEmpty = header(customerEmail, address, "Re: [" + key + "] 相談")
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/mixed; boundary=outer\r\n\r\n"
                + "--outer\r\nContent-Type: text/plain\r\nContent-Disposition: attachment; filename=empty.txt\r\n\r\n\r\n"
                + "--outer--\r\n";

        assertThat(read(receive(raw), "$.outcome")).isEqualTo("COMMENTED");
        assertThat(read(receive(onlyEmpty), "$.outcome")).isEqualTo("EMPTY_REPLY");

        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", agent),
                        "$[?(@.change.type == 'COMMENTED')].change.attachments[*].fileName"))
                .containsExactly("log.txt");
        assertThat(readAll(get("/api/requests/" + key + "/attachments", customer), "$"))
                .isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-242")
    void aMailWithoutTextOpensARequestWithoutDetails() {
        String raw = header(customerEmail, address, "HTML だけ")
                + "MIME-Version: 1.0\r\nContent-Type: text/html; charset=UTF-8\r\n\r\n<p>HTML</p>\r\n";

        String key = read(receive(raw), "$.request");

        assertThat(read(get("/api/requests/" + key, customer), "$.details")).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-242")
    void aMultipartMailWithoutTextOpensARequestWithoutDetails() {
        String raw = header(customerEmail, address, "HTML の部分だけ")
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/alternative; boundary=only\r\n\r\n"
                + "--only\r\nContent-Type: text/html; charset=UTF-8\r\n\r\n<p>HTML</p>\r\n"
                + "--only--\r\n";

        MvcTestResult received = receive(raw);

        assertThat(read(received, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(get("/api/requests/" + read(received, "$.request"), customer), "$.details"))
                .isEmpty();
    }

    @Test
    void unreadableMailsAreRejected() {
        assertThat(receive("To: " + address + "\r\nSubject: 送信者なし\r\n\r\n本文\r\n"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(receive("From: not an address\r\nTo: " + address + "\r\nSubject: x\r\n\r\n本文\r\n"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Requirement(id = "R69-0-242")
    void recipientsThatAreNotAddressesAreSkipped() {
        String raw = "Message-ID: <" + itServiceKey + ".group@mail.example>\r\n"
                + "From: Alice <" + customerEmail + ">\r\n"
                + "To: undisclosed-recipients:;, Help <" + address + ">\r\n"
                + "Subject: group\r\n\r\n本文\r\n";

        assertThat(read(receive(raw), "$.outcome")).isEqualTo("CREATED");
    }

    @Test
    @Requirement(id = "R69-0-251", value = "受信用の API にメールを渡せるのは、メール受信サービスのトークンを持つものだけ")
    void onlyTheMailGatewayMayDeliverMail() {
        String raw = mail(customerEmail, address, "なりすまし", "");

        assertThat(mvc.post()
                        .uri("/api/inbound-mail")
                        .contentType("message/rfc822")
                        .content(raw)
                        .exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.post()
                        .uri("/api/inbound-mail")
                        .header("Authorization", "Bearer wrong")
                        .contentType("message/rfc822")
                        .content(raw)
                        .exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.post()
                        .uri("/api/inbound-mail")
                        .with(customer)
                        .with(csrf())
                        .contentType("message/rfc822")
                        .content(raw)
                        .exchange())
                .hasStatus4xxClientError();
        assertThat(readAll(get("/api/requests/mine", customer), "$[*].summary")).doesNotContain("なりすまし");
        assertThat(mvc.get()
                        .uri("/api/requests/mine")
                        .header("Authorization", "Bearer " + INBOUND_MAIL_TOKEN)
                        .exchange())
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Requirement(id = "R69-0-388", value = "メールの受付の受信アドレスとリクエストタイプは、主管部の責任者と管理者が決めて止められ、スタッフは見られる")
    void adminsAndLeadsTurnOffTheEmailChannelThatStaffSee() {
        assertThat(get(channelUri(itServiceKey), admin))
                .bodyJson()
                .isLenientlyEqualTo(
                        "{\"channel\":{\"address\":\"" + address + "\",\"requestTypeId\":\"" + typeId + "\"}}");
        assertThat(get(channelUri(itServiceKey), agent)).hasStatusOk();
        assertThat(put(channelUri(itServiceKey), Map.of("address", address, "requestTypeId", typeId), agent))
                .hasStatus(HttpStatus.FORBIDDEN);

        assertThat(mvc.delete().uri(channelUri(itServiceKey)).with(admin).with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get(channelUri(itServiceKey), admin)).bodyJson().isLenientlyEqualTo("{\"channel\":null}");
        assertThat(read(receive(mail(customerEmail, address, "止めた後", "")), "$.outcome"))
                .isEqualTo("NO_SERVICE");
    }

    @Test
    @Requirement(id = "R69-0-388")
    void theEmailChannelMustBeValid() {
        String otherItService = itServiceKey + "X";
        assertThat(post("/api/services", Map.of("key", otherItService, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreignType = createType(otherItService, "別の種類");

        assertThat(put(channelUri(itServiceKey), Map.of("address", "not an address", "requestTypeId", typeId), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(channelUri(itServiceKey), Map.of("address", address, "requestTypeId", foreignType), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(channelUri(otherItService), Map.of("address", address, "requestTypeId", foreignType), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(get(channelUri(otherItService), admin)).bodyJson().isLenientlyEqualTo("{\"channel\":null}");
    }

    @Test
    @Requirement(id = "R69-0-387")
    void theRequestTypeForEmailCannotBeDeleted() {
        String spare = createType(itServiceKey, "予備");
        String types = "/api/services/" + itServiceKey + "/request-types/";

        assertThat(mvc.delete().uri(types + typeId).with(admin).with(csrf())).hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.delete().uri(types + spare).with(admin).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
    }

    private String createType(String itService, String name) {
        return read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private static String channelUri(String itService) {
        return "/api/services/" + itService + "/email-channel";
    }

    private MvcTestResult receive(String raw) {
        return receive(raw, "127.0.0.1");
    }

    private MvcTestResult receive(String raw, String from) {
        return mvc.post()
                .uri("/api/inbound-mail")
                .with(request -> {
                    request.setRemoteAddr(from);
                    return request;
                })
                .header("Authorization", "Bearer " + INBOUND_MAIL_TOKEN)
                .contentType("message/rfc822")
                .content(raw.getBytes(StandardCharsets.UTF_8))
                .exchange();
    }

    private String mail(String from, String to, String subject, String text) {
        return header(from, to, "=?UTF-8?B?" + base64(subject) + "?=")
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n\r\n"
                + base64(text) + "\r\n";
    }

    private String header(String from, String to, String subject) {
        messages++;
        return DMARC_PASSED
                + "Message-ID: <" + itServiceKey + "." + messages + "@mail.example>\r\n"
                + "From: Sender <" + from + ">\r\n"
                + "To: Help <" + to + ">\r\n"
                + "Subject: " + subject + "\r\n";
    }

    private static String withoutMessageId(String raw) {
        String unverified = unverified(raw);
        return DMARC_PASSED + unverified.substring(unverified.indexOf("\r\n") + 2);
    }

    private static String unverified(String raw) {
        return raw.replace(DMARC_PASSED, "");
    }

    private static String base64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
