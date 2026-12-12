package com.example.backend.servicedesk.sla.application;

import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import com.example.backend.servicedesk.sla.domain.SlaStart;
import com.example.backend.servicedesk.sla.domain.SlaStop;
import com.example.backend.shared.domain.SettingChange;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

final class SlaChanges {

    private SlaChanges() {}

    static List<SettingChange> between(List<SlaMetric> metrics, MetricGoals before, MetricGoals after) {
        return metrics.stream()
                .flatMap(metric -> Arrays.stream(Priority.values())
                        .map(priority -> new SettingChange(
                                "sla." + metric.name() + "." + priority.name(),
                                target(before, savedId(metric), priority),
                                target(after, savedId(metric), priority))))
                .filter(change -> !change.before().equals(change.after()))
                .toList();
    }

    private static SlaMetricId savedId(SlaMetric metric) {
        return Objects.requireNonNull(metric.id(), "only saved metrics change their goals");
    }

    private static String target(MetricGoals goals, SlaMetricId metric, Priority priority) {
        Duration target = goals.goals().getOrDefault(metric, Map.of()).get(priority);
        return target == null ? "" : String.valueOf(target.toMinutes());
    }

    static String describe(List<SlaMetric> metrics) {
        return metrics.stream().map(SlaChanges::describe).collect(Collectors.joining("、"));
    }

    private static String describe(SlaMetric metric) {
        String paused =
                metric.pausedIn().stream().sorted().map(SlaChanges::statusName).collect(Collectors.joining(" / "));
        String goals = metric.orderedGoals().stream()
                .map(goal -> goal.getKey().name() + " " + goal.getValue().toMinutes() + " 分")
                .collect(Collectors.joining(" / "));
        return metric.name() + "（開始: " + startName(metric.startsOn()) + "、停止: " + stopName(metric.stopsOn()) + "、一時停止: "
                + (paused.isEmpty() ? "なし" : paused) + "、目標: " + goals + "）";
    }

    private static String startName(SlaStart start) {
        return switch (start) {
            case REQUEST_CREATED -> "依頼の作成";
            case WORK_STARTED -> "作業の開始";
        };
    }

    private static String stopName(SlaStop stop) {
        return switch (stop) {
            case FIRST_REPLY -> "最初の返信";
            case WORK_STARTED -> "作業の開始";
            case RESOLVED -> "解決";
        };
    }

    private static String statusName(StatusCategory status) {
        return switch (status) {
            case WAITING_FOR_SUPPORT -> "サポート待ち";
            case IN_PROGRESS -> "対応中";
            case WAITING_FOR_CUSTOMER -> "お客様の返信待ち";
            case WAITING_FOR_VENDOR -> "委託先の対応待ち";
            case RESOLVED -> "解決済み";
            case CLOSED -> "完了";
        };
    }
}
