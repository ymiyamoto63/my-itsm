package com.example.backend.analytics.report.web;

import com.example.backend.analytics.report.domain.ChangeOutcome;
import com.example.backend.analytics.report.domain.FirstContact;
import com.example.backend.analytics.report.domain.ProjectReport;
import com.example.backend.analytics.report.domain.ResponseSpeed;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ReportResponse(
        List<ProjectReport.Day> days,
        List<ProjectReport.SlaResult> sla,
        List<ProjectReport.CustomSlaResult> customSla,
        ResponseSpeed speed,
        FirstContact firstContact,
        ChangeOutcome changes,
        List<Integer> ratings,
        List<AssigneeItem> byAssignee,
        List<ProjectReport.CategoryCount> byWorkCategory,
        List<ProjectReport.TypeCount> byRequestType) {

    record Person(UUID id, String displayName) {}

    record AssigneeItem(@Nullable Person assignee, int total, int open) {}

    static ReportResponse of(ProjectReport report) {
        return new ReportResponse(
                report.days(),
                report.sla(),
                report.customSla(),
                report.speed(),
                report.firstContact(),
                report.changes(),
                report.ratings(),
                report.byAssignee().stream()
                        .map(count -> new AssigneeItem(
                                count.assignee() == null
                                        ? null
                                        : new Person(
                                                count.assignee().id().value(),
                                                count.assignee().displayName()),
                                count.total(),
                                count.open()))
                        .toList(),
                report.byWorkCategory(),
                report.byRequestType());
    }
}
