package com.example.backend.platform.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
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
    private String supportDesk = "";
    private String typeId = "";
    private String due = "";
    private String count = "";
    private String agreed = "";

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("kinds.admin@example.com", "管理者", "ADMIN");
        alice = signedIn("kinds.alice@example.com", "アリス", "CUSTOMER");
        supportDesk = "FK" + RUNS.incrementAndGet();
        assertThat(post("/api/support-desks", Map.of("key", supportDesk, "name", "項目", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        MvcTestResult type = post(
                "/api/support-desks/" + supportDesk + "/request-types",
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
    void aCustomerPicksSeveralOptionsOfAMultiSelect() {
        RequestPostProcessor admin = signedIn("kinds.admin@example.com", "管理者", "ADMIN");
        MvcTestResult type = post(
                "/api/support-desks/" + supportDesk + "/request-types",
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
                "/api/support-desks/" + supportDesk + "/requests",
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
                "/api/support-desks/" + supportDesk + "/requests",
                Map.of("requestTypeId", typeId, "summary", "貸し出し", "details", "", "answers", answers),
                alice);
    }
}
