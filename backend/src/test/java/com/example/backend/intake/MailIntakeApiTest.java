package com.example.backend.intake;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.example.backend.ApiTest;
import com.example.backend.Mailpit.ReceivedMail;
import com.example.backend.tenant.domain.TenantId;
import java.nio.charset.StandardCharsets;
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
    private String projectKey = "";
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

        projectKey = "M" + run + "M";
        address = "help" + run + "@home." + MAIL_DOMAIN;
        assertThat(post("/api/projects", Map.of("key", projectKey, "name", "メール", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = createType(projectKey, "メールの相談");
        assertThat(put(
                        channelUri(projectKey),
                        Map.of("address", " " + address.toUpperCase(Locale.ROOT) + " ", "requestTypeId", typeId),
                        admin))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(
                        "{\"channel\":{\"address\":\"" + address + "\",\"requestTypeId\":\"" + typeId + "\"}}");
    }

    @Test
    void aMailToTheProjectAddressOpensARequestForTheSender() {
        MvcTestResult received = receive(mail(customerEmail, address, "PC が動かない", "電源が入りません"));

        assertThat(received).hasStatusOk();
        assertThat(read(received, "$.outcome")).isEqualTo("CREATED");
        String key = read(received, "$.request");
        assertThat(key).startsWith(projectKey + "-");
        MvcTestResult request = get("/api/requests/" + key, customer);
        assertThat(read(request, "$.summary")).isEqualTo("PC が動かない");
        assertThat(read(request, "$.details")).isEqualTo("電源が入りません");
        assertThat(read(request, "$.requestTypeName")).isEqualTo("メールの相談");

        List<ReceivedMail> notified = mailpit.receivedBy(customerEmail);
        assertThat(notified).extracting(ReceivedMail::subject).containsExactly("[" + key + "] 依頼を受け付けました: PC が動かない");
        assertThat(notified.getFirst().replyTo()).containsExactly(address);
    }

    @Test
    void aMailedRequestGoesToTheOnlyServiceAccountOfTheSender() {
        String branch = serviceAccountOnlyFor("メールの拠点 " + projectKey, List.of(customerEmail), admin);

        String fromBranch = read(receive(mail(customerEmail, address, "拠点から", "")), "$.request");
        String fromDefault = read(receive(mail(otherEmail, address, "既定から", "")), "$.request");

        assertThat(get("/api/requests/" + fromBranch, customer)).hasStatusOk();
        assertThat(serviceAccountOf(fromBranch)).isEqualTo(branch);
        assertThat(serviceAccountOf(fromDefault))
                .isEqualTo(defaultServiceAccount().value().toString());
    }

    @Test
    void aMailedRequestAsksForApprovalLikeAnyOther() {
        askForApprovalOnArrival(projectKey, List.of(agentEmail), admin);

        String key = read(receive(mail(customerEmail, address, "備品の購入", "モニターを 1 台")), "$.request");

        assertThat(readAll(get("/api/approvals", agent), "$[*].key")).containsExactly(key);
    }

    @Test
    void theSameMailIsOnlyTakenOnce() {
        String raw = mail(customerEmail, address, "二重送信", "本文");

        assertThat(read(receive(raw), "$.outcome")).isEqualTo("CREATED");
        MvcTestResult again = receive(raw);

        assertThat(read(again, "$.outcome")).isEqualTo("DUPLICATE");
        assertThat(readAll(get("/api/requests/mine", customer), "$[*].summary")).containsOnlyOnce("二重送信");
    }

    @Test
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
    void anAgentOutsideTheServiceAccountCannotCommentByMail() {
        serviceAccountOnlyFor("メールの外 " + projectKey, List.of(agentEmail), admin);
        String key = read(receive(mail(customerEmail, address, "既定の相談", "")), "$.request");

        MvcTestResult replied = receive(mail(agentEmail, address, "Re: [" + key + "] 既定の相談", "外から書きます"));

        assertThat(read(replied, "$.request")).isNotEqualTo(key);
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", customer),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .isEmpty();
    }

    @Test
    void anAgentOutsideTheProjectCannotCommentByMail() {
        String key = read(receive(mail(customerEmail, address, "人事の相談", "")), "$.request");
        String handlerEmail = "intake.handler." + projectKey.toLowerCase(Locale.ROOT) + "@example.com";
        signedIn(handlerEmail, "担当の人", "AGENT");
        handOnlyTo(projectKey, List.of(handlerEmail), admin);

        MvcTestResult replied = receive(mail(agentEmail, address, "Re: [" + key + "] 人事の相談", "外から書きます"));

        assertThat(read(replied, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(replied, "$.request")).isNotEqualTo(key);
        assertThat(readAll(
                        get("/api/requests/" + key + "/activity", customer),
                        "$[?(@.change.type == 'COMMENTED')].change.body"))
                .isEmpty();
    }

    @Test
    void aMailAboutSomeoneElsesRequestOpensANewOne() {
        String key = read(receive(mail(customerEmail, address, "アリスの依頼", "")), "$.request");

        MvcTestResult other = receive(mail(otherEmail, address, "Re: [" + key + "] アリスの依頼", "私も"));

        assertThat(read(other, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(other, "$.request")).isNotEqualTo(key);
    }

    @Test
    void aReplyToAClosedRequestOpensANewOne() {
        String key = read(receive(mail(customerEmail, address, "終わった依頼", "")), "$.request");
        assertThat(transition(key, "RESOLVED", agent)).hasStatusOk();
        assertThat(transition(key, "CLOSED", agent)).hasStatusOk();

        MvcTestResult replied = receive(mail(customerEmail, address, "Re: [" + key + "] 終わった依頼", "また起きました"));

        assertThat(read(replied, "$.outcome")).isEqualTo("CREATED");
        assertThat(read(replied, "$.request")).isNotEqualTo(key);
    }

    @Test
    void aReplyWithOnlyTheQuotedMailIsIgnored() {
        String key = read(receive(mail(customerEmail, address, "空の返信", "")), "$.request");

        MvcTestResult replied = receive(mail(customerEmail, address, "Re: [" + key + "]", "> 前のメール\n"));

        assertThat(read(replied, "$.outcome")).isEqualTo("EMPTY_REPLY");
    }

    @Test
    void anUnknownSenderBecomesACustomerWhileSignUpIsOpen() {
        String stranger = "stranger" + RUNS.get() + "@example.com";
        assertThat(put("/api/settings/sign-up", Map.of("open", true), admin)).hasStatusOk();
        try {
            MvcTestResult received = receive(mail(stranger, address, "初めての相談", "アカウントがありません"));

            assertThat(read(received, "$.outcome")).isEqualTo("CREATED");
            String key = read(received, "$.request");
            assertThat(read(get("/api/users?q=" + stranger, admin), "$[0].displayName"))
                    .isEqualTo("Sender");
            assertThat(read(get("/api/users?q=" + stranger, admin), "$[0].status"))
                    .isEqualTo("INVITED");
            assertThat(read(get("/api/requests/" + key, agent), "$.reporter.id"))
                    .isEqualTo(idOf(stranger));
            assertThat(mailpit.receivedBy(stranger))
                    .extracting(ReceivedMail::subject)
                    .containsExactlyInAnyOrder("アカウントの登録", "[" + key + "] 依頼を受け付けました: 初めての相談");
        } finally {
            put("/api/settings/sign-up", Map.of("open", false), admin);
        }
    }

    @Test
    void mailsNobodyShouldActOnAreIgnored() {
        assertThat(read(receive(mail("stranger@example.com", address, "知らない人", "")), "$.outcome"))
                .isEqualTo("UNKNOWN_SENDER");
        assertThat(read(receive(mail(customerEmail, "nobody@support.example", "宛先違い", "")), "$.outcome"))
                .isEqualTo("NO_PROJECT");
        assertThat(read(
                        receive("Auto-Submitted: auto-replied\r\n" + mail(customerEmail, address, "不在です", "")),
                        "$.outcome"))
                .isEqualTo("AUTOMATED");
        assertThat(read(receive("Auto-Submitted: no\r\n" + mail(customerEmail, address, "手で送った", "")), "$.outcome"))
                .isEqualTo("CREATED");
    }

    @Test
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
    void aMailWithoutTextOpensARequestWithoutDetails() {
        String raw = header(customerEmail, address, "HTML だけ")
                + "MIME-Version: 1.0\r\nContent-Type: text/html; charset=UTF-8\r\n\r\n<p>HTML</p>\r\n";

        String key = read(receive(raw), "$.request");

        assertThat(read(get("/api/requests/" + key, customer), "$.details")).isEmpty();
    }

    @Test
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
    void recipientsThatAreNotAddressesAreSkipped() {
        String raw = "Message-ID: <" + projectKey + ".group@mail.example>\r\n"
                + "From: Alice <" + customerEmail + ">\r\n"
                + "To: undisclosed-recipients:;, Help <" + address + ">\r\n"
                + "Subject: group\r\n\r\n本文\r\n";

        assertThat(read(receive(raw), "$.outcome")).isEqualTo("CREATED");
    }

    @Test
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
    void adminsSeeAndTurnOffTheEmailChannel() {
        assertThat(get(channelUri(projectKey), admin))
                .bodyJson()
                .isLenientlyEqualTo(
                        "{\"channel\":{\"address\":\"" + address + "\",\"requestTypeId\":\"" + typeId + "\"}}");
        assertThat(get(channelUri(projectKey), agent)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(put(channelUri(projectKey), Map.of("address", address, "requestTypeId", typeId), agent))
                .hasStatus(HttpStatus.FORBIDDEN);

        assertThat(mvc.delete().uri(channelUri(projectKey)).with(admin).with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(get(channelUri(projectKey), admin)).bodyJson().isLenientlyEqualTo("{\"channel\":null}");
        assertThat(read(receive(mail(customerEmail, address, "止めた後", "")), "$.outcome"))
                .isEqualTo("NO_PROJECT");
    }

    @Test
    void theEmailChannelMustBeValid() {
        String otherProject = projectKey + "X";
        assertThat(post("/api/projects", Map.of("key", otherProject, "name", "別", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String foreignType = createType(otherProject, "別の種類");

        assertThat(put(channelUri(projectKey), Map.of("address", "not an address", "requestTypeId", typeId), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(channelUri(projectKey), Map.of("address", address, "requestTypeId", foreignType), admin))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(channelUri(otherProject), Map.of("address", address, "requestTypeId", foreignType), admin))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(get(channelUri(otherProject), admin)).bodyJson().isLenientlyEqualTo("{\"channel\":null}");
    }

    @Test
    void theRequestTypeForEmailCannotBeDeleted() {
        String spare = createType(projectKey, "予備");
        String types = "/api/projects/" + projectKey + "/request-types/";

        assertThat(mvc.delete().uri(types + typeId).with(admin).with(csrf())).hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.delete().uri(types + spare).with(admin).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
    }

    private String createType(String project, String name) {
        return read(
                post(
                        "/api/projects/" + project + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    private static String channelUri(String project) {
        return "/api/projects/" + project + "/email-channel";
    }

    @Test
    void aMailSentToNoTenantGoesToTheTenantOfItsAddress() {
        String slug = "mailer" + projectKey.toLowerCase(Locale.ROOT);
        TenantId other = createTenant(slug);
        RequestPostProcessor otherAdmin = signedInAt(other, slug, "intake.other.admin@example.com", "よその管理者", "ADMIN");
        String otherAddress = "help@" + slug + "." + MAIL_DOMAIN;
        signedInAt(other, slug, customerEmail, "よそのアリス", "CUSTOMER");
        assertThat(post("/api/projects", Map.of("key", "OM", "name", "よそ", "description", ""), otherAdmin))
                .hasStatus(HttpStatus.CREATED);
        String otherType = read(
                post(
                        "/api/projects/OM/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        otherAdmin),
                "$.id");
        assertThat(get(channelUri("OM"), otherAdmin))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.domain")
                .isEqualTo(slug + "." + MAIL_DOMAIN);
        assertThat(put(channelUri("OM"), Map.of("address", address, "requestTypeId", otherType), otherAdmin))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("the address must end with @" + slug + "." + MAIL_DOMAIN);
        assertThat(put(channelUri("OM"), Map.of("address", otherAddress, "requestTypeId", otherType), otherAdmin))
                .hasStatusOk();

        MvcTestResult here = receiveWithoutATenant(mail(customerEmail, address, "こちらへ", ""));
        MvcTestResult there = receiveWithoutATenant(mail(customerEmail, otherAddress, "よそへ", ""));
        MvcTestResult nowhere = receiveWithoutATenant(mail(customerEmail, "help@nosuch." + MAIL_DOMAIN, "どこにも", ""));

        assertThat(read(here, "$.request")).startsWith(projectKey + "-");
        assertThat(read(there, "$.request")).startsWith("OM-");
        assertThat(get("/api/requests/" + read(there, "$.request"), otherAdmin)).hasStatusOk();
        assertThat(get("/api/requests/" + read(there, "$.request"), admin)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(read(nowhere, "$.outcome")).isEqualTo("NO_PROJECT");
        assertThat(read(receiveWithoutATenant(mail(customerEmail, "help@a.io", "短い宛先", "")), "$.outcome"))
                .isEqualTo("NO_PROJECT");

        assertThat(jdbc.sql("SELECT set_tenant_status(:id, 'SUSPENDED')")
                        .param("id", other.value())
                        .query(Boolean.class)
                        .single())
                .isTrue();
        MvcTestResult paused = receiveWithoutATenant(mail(customerEmail, otherAddress, "停止中へ", ""));
        assertThat(read(paused, "$.outcome")).isEqualTo("NO_PROJECT");
        assertThat(jdbc.sql("SELECT set_tenant_status(:id, 'ACTIVE')")
                        .param("id", other.value())
                        .query(Boolean.class)
                        .single())
                .isTrue();
    }

    private MvcTestResult receiveWithoutATenant(String raw) {
        return mvc.post()
                .uri("/api/inbound-mail")
                .with(request -> {
                    request.setServerName("localhost");
                    return request;
                })
                .header("Authorization", "Bearer " + INBOUND_MAIL_TOKEN)
                .contentType("message/rfc822")
                .content(raw.getBytes(StandardCharsets.UTF_8))
                .exchange();
    }

    private MvcTestResult receive(String raw) {
        return mvc.post()
                .uri("/api/inbound-mail")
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
        return "Message-ID: <" + projectKey + "." + messages + "@mail.example>\r\n"
                + "From: Sender <" + from + ">\r\n"
                + "To: Help <" + to + ">\r\n"
                + "Subject: " + subject + "\r\n";
    }

    private static String withoutMessageId(String raw) {
        return raw.substring(raw.indexOf("\r\n") + 2);
    }

    private static String base64(String value) {
        return java.util.Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
