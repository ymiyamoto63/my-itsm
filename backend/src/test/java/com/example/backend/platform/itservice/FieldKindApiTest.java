package com.example.backend.platform.itservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class FieldKindApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor alice;
    private String itService = "";
    private String typeId = "";
    private String due = "";
    private String count = "";
    private String agreed = "";

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("kinds.admin@example.com", "管理者", "ADMIN");
        alice = signedIn("kinds.alice@example.com", "アリス", "CUSTOMER");
        itService = "FK" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "項目", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/services/" + itService + "/request-types",
                Map.of(
                        "name",
                        "PC の貸し出し",
                        "description",
                        "",
                        "workCategory",
                        "SERVICE_REQUEST",
                        "fields",
                        List.of(
                                field("返却日", "DATE", false),
                                field("台数", "NUMBER", true),
                                field("規約に同意する", "CHECKBOX", true))),
                admin);
        assertThat(type).hasStatus(HttpStatus.CREATED);
        typeId = read(type, "$.id");
        due = read(type, "$.fields[0].id");
        count = read(type, "$.fields[1].id");
        agreed = read(type, "$.fields[2].id");
    }

    @Test
    @Requirement(id = "R69-0-186", value = "依頼の入力項目には日付・数値・チェックボックス・複数選択があり、依頼は答えを項目の種類とともに残す")
    void aCustomerAnswersDatesNumbersAndCheckboxesAndTheRequestKeepsTheirKinds() {
        MvcTestResult created = submit(Map.of(due, "2026-12-24", count, " 3 ", agreed, "true"));

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created)
                .bodyJson()
                .extractingPath("$.answers[*].kind")
                .isEqualTo(List.of("DATE", "NUMBER", "CHECKBOX"));
        assertThat(created)
                .bodyJson()
                .extractingPath("$.answers[*].value")
                .isEqualTo(List.of("2026-12-24", "3", "true"));
        assertThat(get("/api/requests/" + read(created, "$.key"), alice))
                .bodyJson()
                .extractingPath("$.answers[*].kind")
                .isEqualTo(List.of("DATE", "NUMBER", "CHECKBOX"));
    }

    @Test
    @Requirement(id = "R69-0-187", value = "項目の種類に合わない答えや、必須の項目が空の依頼は受け付けない")
    void answersOfTheWrongShapeAreRejected() {
        assertThat(submit(Map.of(due, "来週", count, "3", agreed, "true"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(Map.of(count, "三", agreed, "true"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(submit(Map.of(count, "3", agreed, "")))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("規約に同意する is required");
        assertThat(submit(Map.of(count, "3", agreed, "true"))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-186")
    void aCustomerPicksSeveralOptionsOfAMultiSelect() {
        RequestPostProcessor admin = signedIn("kinds.admin@example.com", "管理者", "ADMIN");
        MvcTestResult type = post(
                "/api/services/" + itService + "/request-types",
                Map.of(
                        "name",
                        "拠点の障害",
                        "description",
                        "",
                        "workCategory",
                        "INCIDENT",
                        "fields",
                        List.of(Map.of(
                                "label",
                                "拠点",
                                "kind",
                                "MULTI_SELECT",
                                "required",
                                true,
                                "options",
                                List.of("東京", "大阪")))),
                admin);
        assertThat(type).bodyJson().extractingPath("$.fields[0].kind").isEqualTo("MULTI_SELECT");
        String sites = read(type, "$.fields[0].id");

        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of(
                        "requestTypeId",
                        read(type, "$.id"),
                        "summary",
                        "停電",
                        "details",
                        "",
                        "answers",
                        Map.of(sites, "大阪\n東京")),
                alice);

        assertThat(created).hasStatus(HttpStatus.CREATED);
        assertThat(created).bodyJson().extractingPath("$.answers[0].value").isEqualTo("東京\n大阪");
    }

    private static Map<String, Object> field(String label, String kind, boolean required) {
        return Map.of("label", label, "kind", kind, "required", required, "options", List.of());
    }

    private MvcTestResult submit(Map<String, String> answers) {
        return post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", "貸し出し", "details", "", "answers", answers),
                alice);
    }
}
