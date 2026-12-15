package com.example.backend.analytics.csvexport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import com.example.backend.shared.domain.CsvTable;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class ReportExportApiTest extends ApiTest {

    private static final AtomicInteger RUNS = new AtomicInteger();

    private RequestPostProcessor admin;
    private RequestPostProcessor agent;
    private RequestPostProcessor alice;
    private String itService = "";

    @BeforeEach
    void setUp() {
        admin = signedIn("report-export.admin@example.com", "管理者", "ADMIN");
        agent = signedIn("report-export.agent@example.com", "担当者", "AGENT");
        alice = signedIn("report-export.alice@example.com", "アリス", "CUSTOMER");
        itService = "RE" + RUNS.incrementAndGet();
        assertThat(post("/api/services", Map.of("key", itService, "name", "集計の書き出し", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    @Requirement(id = "R69-0-283", value = "スタッフはサービスのレポートを、期間を決めて、集計と項目ごとの件数の CSV で書き出せる")
    void staffDownloadTheReportOfAPeriodAsRowsOfCounts() {
        assertThat(put(
                        "/api/services/" + itService + "/sla-metrics",
                        Map.of(
                                "metrics",
                                List.of(Map.of(
                                        "name",
                                        "解決まで",
                                        "startsOn",
                                        "REQUEST_CREATED",
                                        "stopsOn",
                                        "RESOLVED",
                                        "pausedIn",
                                        List.of(),
                                        "goals",
                                        List.of(Map.of("priority", "MEDIUM", "targetMinutes", 600))))),
                        admin))
                .hasStatusOk();
        String outage = submit(type("故障", "INCIDENT"));
        submit(type("相談", "SERVICE_REQUEST"));
        assertThat(put(
                        "/api/requests/" + outage + "/assignee",
                        Map.of("assigneeId", idOf("report-export.agent@example.com")),
                        agent))
                .hasStatusOk();
        assertThat(transition(outage, "RESOLVED", agent)).hasStatusOk();
        assertThat(put("/api/requests/" + outage + "/satisfaction", Map.of("rating", 5, "comment", ""), alice))
                .hasStatusOk();
        String today = LocalDate.now(ZoneId.of("Asia/Tokyo")).toString();

        MvcTestResult result =
                get("/api/services/" + itService + "/report/export?from=" + today + "&to=" + today, agent);

        assertThat(result).hasStatusOk().hasContentType("text/csv;charset=UTF-8");
        assertThat(result.getResponse().getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"report-" + itService + ".csv\"");
        List<String> lines = lines(result);
        assertThat(lines.get(0)).isEqualTo(CsvTable.BYTE_ORDER_MARK + "\"集計\",\"項目\",\"件数\"");
        assertThat(lines)
                .contains(
                        "\"作成\",\"" + today + "\",\"2\"",
                        "\"解決\",\"" + today + "\",\"1\"",
                        "\"満足度\",\"★1\",\"0\"",
                        "\"満足度\",\"★5\",\"1\"",
                        "\"担当者\",\"担当者\",\"1\"",
                        "\"担当者\",\"未割り当て\",\"1\"",
                        "\"担当者 (未解決)\",\"担当者\",\"0\"",
                        "\"担当者 (未解決)\",\"未割り当て\",\"1\"",
                        "\"作業の種類\",\"サービスリクエスト\",\"1\"",
                        "\"作業の種類\",\"インシデント\",\"1\"",
                        "\"リクエストタイプ\",\"故障\",\"1\"",
                        "\"リクエストタイプ\",\"相談\",\"1\"",
                        "\"SLA の達成\",\"解決まで\",\"1\"",
                        "\"SLA の超過\",\"解決まで\",\"0\"",
                        "\"対応の速さ\",\"初回応答した依頼\",\"0\"",
                        "\"対応の速さ\",\"初回応答までの平均 (分)\",\"\"",
                        "\"対応の速さ\",\"解決した依頼\",\"1\"",
                        "\"一次解決\",\"解決した依頼\",\"1\"",
                        "\"一次解決\",\"最初の対応で解決した依頼\",\"1\"",
                        "\"変更\",\"期間内の変更\",\"0\"",
                        "\"変更\",\"失敗\",\"0\"")
                .anyMatch(line -> line.matches("\"対応の速さ\",\"解決までの平均 \\(分\\)\",\"\\d+\""))
                .hasSize(28);

        assertThat(lines(get("/api/services/" + itService + "/report/export?days=7", agent)))
                .filteredOn(line -> line.startsWith("\"作成\""))
                .hasSize(7);
    }

    @Test
    @Requirement(id = "R69-0-284")
    void onlyStaffDownloadTheReportAndAPeriodIsRequired() {
        assertThat(get("/api/services/" + itService + "/report/export?days=7", alice))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get("/api/services/" + itService + "/report/export", agent)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/" + itService + "/report/export?from=2026-11-01", agent))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/services/NOPE/report/export?days=7", agent)).hasStatus(HttpStatus.NOT_FOUND);
    }

    private static List<String> lines(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return List.of(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8).split("\r\n"));
    }

    private String type(String name, String category) {
        return read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", name, "description", "", "workCategory", category, "fields", List.of()),
                        admin),
                "$.id");
    }

    private String submit(String typeId) {
        MvcTestResult created = post(
                "/api/services/" + itService + "/requests",
                Map.of("requestTypeId", typeId, "summary", "困っています", "details", "", "answers", Map.of()),
                alice);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        return read(created, "$.key");
    }
}
