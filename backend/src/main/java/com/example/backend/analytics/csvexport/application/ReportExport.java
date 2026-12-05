package com.example.backend.analytics.csvexport.application;

import com.example.backend.analytics.report.application.SupportDeskReports;
import com.example.backend.analytics.report.domain.ReportRange;
import com.example.backend.analytics.report.domain.SupportDeskReport;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.CsvTable;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ReportExport {

    static final List<String> HEADER = List.of("集計", "項目", "件数");

    private final SupportDeskReports reports;

    public ReportExport(SupportDeskReports reports) {
        this.reports = reports;
    }

    @Transactional(readOnly = true)
    public CsvTable report(SupportDeskKey supportDesk, ReportRange range) {
        SupportDeskReport report = reports.report(supportDesk, range);
        List<Integer> ratings = report.ratings();
        return new CsvTable(
                HEADER,
                Stream.of(
                                report.days().stream()
                                        .map(day -> row("作成", day.date().toString(), day.created())),
                                report.days().stream()
                                        .map(day -> row("解決", day.date().toString(), day.resolved())),
                                report.sla().stream()
                                        .map(result -> row("SLA の達成", metric(result.metric()), result.met())),
                                report.sla().stream()
                                        .map(result -> row("SLA の違反", metric(result.metric()), result.breached())),
                                report.customSla().stream()
                                        .map(result -> row("SLA の達成", result.metric(), result.met())),
                                report.customSla().stream()
                                        .map(result -> row("SLA の違反", result.metric(), result.breached())),
                                Stream.of(
                                        row("対応の速さ", "初回応答した依頼", report.speed().responded()),
                                        row(
                                                "対応の速さ",
                                                "初回応答までの平均 (分)",
                                                report.speed().meanMinutesToRespond()),
                                        row("対応の速さ", "解決した依頼", report.speed().resolved()),
                                        row(
                                                "対応の速さ",
                                                "解決までの平均 (分)",
                                                report.speed().meanMinutesToResolve()),
                                        row(
                                                "一次解決",
                                                "解決した依頼",
                                                report.firstContact().resolved()),
                                        row(
                                                "一次解決",
                                                "最初の対応で解決した依頼",
                                                report.firstContact().resolvedAtFirstContact()),
                                        row("変更", "期間内の変更", report.changes().changes()),
                                        row("変更", "成功", report.changes().succeeded()),
                                        row("変更", "一部成功", report.changes().partlySucceeded()),
                                        row("変更", "失敗", report.changes().failed())),
                                IntStream.range(0, ratings.size())
                                        .mapToObj(index -> row("満足度", "★" + (index + 1), ratings.get(index))),
                                report.byAssignee().stream()
                                        .map(count -> row("担当者", name(count.assignee()), count.total())),
                                report.byAssignee().stream()
                                        .map(count -> row("担当者 (未解決)", name(count.assignee()), count.open())),
                                report.byWorkCategory().stream()
                                        .map(count ->
                                                row("作業の種類", WorkCategoryLabel.of(count.category()), count.total())),
                                report.byRequestType().stream()
                                        .map(count -> row("リクエストタイプ", count.name(), count.total())))
                        .flatMap(rows -> rows)
                        .toList());
    }

    private static List<String> row(String group, String item, int count) {
        return List.of(group, item, Integer.toString(count));
    }

    private static List<String> row(String group, String item, @Nullable Long minutes) {
        return List.of(group, item, minutes == null ? "" : minutes.toString());
    }

    private static String metric(SlaMetric metric) {
        return switch (metric) {
            case FIRST_RESPONSE -> "初回応答";
            case RESOLUTION -> "解決";
        };
    }

    private static String name(@Nullable Participant assignee) {
        return assignee == null ? "未割り当て" : assignee.displayName();
    }
}
