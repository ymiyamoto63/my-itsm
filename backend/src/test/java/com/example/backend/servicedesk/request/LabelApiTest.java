package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class LabelApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String run = "";
    private String itServiceKey = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("label.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("label.agent@example.com", "担当者", "AGENT");
        alice = signedIn("label.alice@example.com", "アリス", "CUSTOMER");
        run = "r" + RUNS.incrementAndGet() + "x" + System.nanoTime();
        itServiceKey = "LB" + RUNS.get();
        assertThat(post("/api/services", Map.of("key", itServiceKey, "name", "ラベル", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itServiceKey + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-16")
    void agentsLabelARequestAndTheHistoryKeepsTheChange() {
        String key = submit();
        String vpn = run + "-vpn";
        String network = run + "-network";
        String submittedAt = read(get("/api/requests/" + key, agent), "$.updatedAt");

        assertThat(label(key, List.of(" " + vpn, network, vpn), agent))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.labels")
                .isEqualTo(List.of(network, vpn));
        assertThat(java.time.Instant.parse(read(get("/api/requests/" + key, agent), "$.updatedAt")))
                .isAfter(java.time.Instant.parse(submittedAt));
        assertThat(label(key, List.of(network, vpn), agent)).hasStatusOk();
        assertThat(label(key, List.of("ＶＰＮ" + run), agent))
                .bodyJson()
                .extractingPath("$.labels")
                .isEqualTo(List.of("VPN" + run));

        MvcTestResult activity = get("/api/requests/" + key + "/activity", agent);
        assertThat(readAll(activity, "$[?(@.change.type == 'LABELS_CHANGED')].change.from"))
                .hasSize(2);
        assertThat(activity)
                .bodyJson()
                .extractingPath("$[?(@.change.type == 'LABELS_CHANGED')].change")
                .isEqualTo(List.of(
                        Map.of("type", "LABELS_CHANGED", "from", List.of(), "to", List.of(network, vpn)),
                        Map.of("type", "LABELS_CHANGED", "from", List.of(network, vpn), "to", List.of("VPN" + run))));
        assertThat(get("/api/requests/" + key, alice))
                .bodyJson()
                .extractingPath("$.labels")
                .isEqualTo(List.of());
        assertThat(readAll(get("/api/requests/" + key + "/activity", alice), "$[*].change.type"))
                .doesNotContain("LABELS_CHANGED");
        assertThat(label(key, List.of(), agent))
                .bodyJson()
                .extractingPath("$.labels")
                .isEqualTo(List.of());
    }

    @Test
    @Requirement(id = "R69-0-16", value = "スタッフは依頼に空白の無い 50 文字までのラベルを 10 個まで付けられ、変更は履歴に残るが、お客様にはラベルもその変更も見えない")
    void labelsAreSingleWordsOfLimitedLengthAndNumber() {
        String key = submit();

        assertThat(label(key, List.of("two words"), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(label(key, List.of("  "), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(label(key, List.of("a".repeat(51)), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(label(key, List.of("a".repeat(50)), agent)).hasStatusOk();
        assertThat(label(key, numbered(11), agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(label(key, numbered(10), agent)).hasStatusOk();
        assertThat(label(key, List.of(run), alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/labels", alice)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @Requirement(id = "R69-0-17", value = "キューはラベルで絞り込め、ラベルの入力では、入れた文字で始まる使われているラベルを、よく使われる順に 10 件まで出す")
    void theQueueNarrowsByLabelAndSuggestsTheLabelsInUse() {
        String vpn = submit();
        String printer = submit();
        String both = submit();
        submit();
        label(vpn, List.of(run + "-vpn"), agent);
        label(printer, List.of(run + "-printer"), agent);
        label(both, List.of(run + "-vpn", run + "-printer"), agent);
        String scope = "/api/queue?itService=" + itServiceKey;

        assertThat(readAll(get(scope + "&label=" + run + "-vpn", agent), "$[*].key"))
                .containsExactlyInAnyOrder(vpn, both);
        assertThat(readAll(get(scope + "&label=" + run + "-vpn&label=" + run + "-printer", agent), "$[*].key"))
                .containsExactlyInAnyOrder(vpn, printer, both);
        assertThat(get(scope + "&label=two words", agent)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(get("/api/labels?prefix=" + run.toUpperCase(java.util.Locale.ROOT), agent))
                .bodyJson()
                .isEqualTo(json(List.of(run + "-printer", run + "-vpn")));
        label(printer, List.of(run + "-printer", run + "-vpn"), agent);
        assertThat(get("/api/labels?prefix=" + run, agent))
                .bodyJson()
                .isEqualTo(json(List.of(run + "-vpn", run + "-printer")));
        assertThat(get("/api/labels?prefix=" + fullWidth(run), agent))
                .bodyJson()
                .isEqualTo(json(List.of(run + "-vpn", run + "-printer")));
        assertThat(get("/api/labels?prefix=" + run + "%", agent)).bodyJson().isEqualTo("[]");
        assertThat(readAll(get("/api/labels", agent), "$[*]")).hasSizeLessThanOrEqualTo(10);
    }

    @Test
    @Requirement(id = "R69-0-377", value = "スタッフは選んだ依頼にまとめてラベルを付けられ、ラベルが上限に達した依頼は飛ばす")
    void aLabelIsAddedToSeveralRequestsAtOnce() {
        String first = submit();
        String full = submit();
        label(full, numbered(10), agent);
        label(first, List.of(run + "-old"), agent);

        MvcTestResult outcome = post(
                "/api/queue/bulk",
                Map.of("keys", List.of(first, full), "change", Map.of("type", "LABEL", "label", run + "-new")),
                agent);

        assertThat(readAll(outcome, "$.updated")).containsExactly(first);
        assertThat(readAll(outcome, "$.skipped")).containsExactly(full);
        assertThat(readAll(get("/api/requests/" + first, agent), "$.labels[*]"))
                .containsExactly(run + "-new", run + "-old");
        assertThat(readAll(
                        post(
                                "/api/queue/bulk",
                                Map.of("keys", List.of(full), "change", Map.of("type", "LABEL", "label", run + "-0")),
                                agent),
                        "$.updated"))
                .containsExactly(full);
        assertThat(post(
                        "/api/queue/bulk",
                        Map.of("keys", List.of(first), "change", Map.of("type", "LABEL", "label", "a b")),
                        agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private List<String> numbered(int count) {
        return IntStream.range(0, count).mapToObj(i -> run + "-" + i).toList();
    }

    private MvcTestResult label(String key, List<String> labels, RequestPostProcessor as) {
        return put("/api/requests/" + key + "/labels", Map.of("labels", labels), as);
    }

    private String submit() {
        MvcTestResult created = post(
                "/api/services/" + itServiceKey + "/requests",
                Map.of("requestTypeId", typeId, "summary", "ラベルの対象", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }

    private String json(Object value) {
        return json.writeValueAsString(value);
    }

    private static String fullWidth(String ascii) {
        return ascii.chars()
                .map(c -> c + 0xFEE0)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }
}
