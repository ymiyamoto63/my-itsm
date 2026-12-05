package com.example.backend.analytics.report.web;

import com.example.backend.analytics.report.domain.ChangeOutcome;
import com.example.backend.analytics.report.domain.FirstContact;
import com.example.backend.analytics.report.domain.ResponseSpeed;
import com.example.backend.analytics.report.domain.SupportDeskReport;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ReportResponse(
        List<SupportDeskReport.Day> days,
        List<SupportDeskReport.SlaResult> sla,
        List<SupportDeskReport.CustomSlaResult> customSla,
        ResponseSpeed speed,
        FirstContact firstContact,
        ChangeOutcome changes,
        List<Integer> ratings,
        List<AssigneeItem> byAssignee,
        List<SupportDeskReport.CategoryCount> byWorkCategory,
        List<SupportDeskReport.TypeCount> byRequestType) {

    record Person(UUID id, String displayName) {}

    record AssigneeItem(@Nullable Person assignee, int total, int open) {}

    static ReportResponse of(SupportDeskReport report) {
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
