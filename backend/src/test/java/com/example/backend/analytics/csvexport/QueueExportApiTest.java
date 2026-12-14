package com.example.backend.analytics.csvexport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.shared.domain.CsvTable;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class QueueExportApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itService = "";
    private String typeId = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("export.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("export.agent@example.com", "担当者", "AGENT");
        alice = signedIn("export.alice@example.com", "アリス", "CUSTOMER");
        itService = "EX" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "書き出し", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        typeId = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", "故障", "description", "", "workCategory", "INCIDENT", "fields", List.of()),
                        admin),
                "$.id");
    }

    @Test
    @Requirement(id = "R69-0-282", value = "スタッフはキューの依頼を、いまの絞り込みのまま、日時を自分のタイムゾーンにした CSV で書き出せ、式に見える値は式として開かれないようにする")
    void agentsDownloadTheFilteredQueueAsCsvInTheirTimeZone() {
        String company = "書き出し商事 " + itService;
        String organization = read(post("/api/organizations", Map.of("name", company), admin), "$.id");
        assertThat(post(
                        "/api/organizations/" + organization + "/members",
                        Map.of("email", "export.alice@example.com"),
                        admin))
                .hasStatus(HttpStatus.CREATED);
        String first = submit("=画面が映らない");
        String second = submit("キーボードが壊れた");
        assertThat(put("/api/requests/" + second + "/labels", Map.of("labels", List.of("ハード", "至急")), agent))
                .hasStatusOk();
        assertThat(put("/api/requests/" + second + "/priority", Map.of("priority", "HIGH"), agent))
                .hasStatusOk();
        assertThat(put(
                        "/api/requests/" + second + "/assignee",
                        Map.of("assigneeId", idOf("export.agent@example.com")),
                        agent))
                .hasStatusOk();

        MvcTestResult result = get("/api/queue/export?itService=" + itService + "&zone=Asia/Tokyo", agent);

        assertThat(result).hasStatusOk().hasContentType("text/csv;charset=UTF-8");
        assertThat(result.getResponse().getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"queue.csv\"");
        List<String> lines = lines(result);
        assertThat(lines.get(0))
                .isEqualTo(CsvTable.BYTE_ORDER_MARK
                        + "\"キー\",\"件名\",\"リクエストタイプ\",\"作業の種類\",\"ステータス\",\"優先度\",\"報告者\",\"報告者の組織\",\"担当者\","
                        + "\"チーム\",\"ラベル\",\"作成日時\",\"更新日時\"");
        assertThat(lines).hasSize(3);
        assertThat(lines.get(1))
                .startsWith("\"" + second + "\",\"キーボードが壊れた\",\"故障\",\"インシデント\",\"サポート待ち\",\"高\",\"アリス\",\"" + company
                        + "\",\"担当者\",\"\"," + "\"ハード 至急\",\"20");
        assertThat(lines.get(2))
                .startsWith("\"" + first + "\",\"'=画面が映らない\",")
                .contains("\"アリス\",\"" + company + "\",\"\",\"\",\"\",");
        String created =
                jdbc.sql("""
                        SELECT to_char(r.created_at AT TIME ZONE 'Asia/Tokyo', 'YYYY-MM-DD HH24:MI')
                        FROM service_requests r JOIN services p ON p.id = r.service_id
                        WHERE p.key = :itService AND r.number = 1
                        """).param("itService", itService).query(String.class).single();
        assertThat(lines.get(2)).contains(",\"" + created + "\",");

        assertThat(lines(get("/api/queue/export?itService=" + itService + "&label=ハード", agent)))
                .hasSize(2);
    }

    @Test
    @Requirement(id = "R69-0-284", value = "キューとレポートの CSV を書き出せるのはスタッフだけ")
    void onlyStaffDownloadTheQueueAndTheTimeZoneIsChecked() {
        assertThat(get("/api/queue/export?itService=" + itService, alice)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/queue/export?itService=" + itService, anonymous())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/queue/export?zone=Mars/Base", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(lines(get("/api/queue/export?itService=" + itService, agent)))
                .hasSize(1);
    }

    private static List<String> lines(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return List.of(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8).split("\r\n"));
    }

    private String submit(String summary) {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", summary, "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
