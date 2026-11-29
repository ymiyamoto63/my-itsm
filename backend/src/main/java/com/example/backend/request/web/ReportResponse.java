package com.example.backend.request.web;

import com.example.backend.request.domain.ProjectReport;
import java.util.List;
import org.jspecify.annotations.Nullable;

record ReportResponse(
        List<ProjectReport.Day> days,
        List<ProjectReport.SlaResult> sla,
        List<Integer> ratings,
        List<AssigneeItem> byAssignee,
        List<ProjectReport.CategoryCount> byWorkCategory,
        List<ProjectReport.TypeCount> byRequestType) {

    record AssigneeItem(@Nullable ParticipantResponse assignee, int total, int open) {}

    static ReportResponse of(ProjectReport report) {
        return new ReportResponse(
                report.days(),
                report.sla(),
                report.ratings(),
                report.byAssignee().stream()
                        .map(count -> new AssigneeItem(
                                ParticipantResponse.ofNullable(count.assignee()), count.total(), count.open()))
                        .toList(),
                report.byWorkCategory(),
                report.byRequestType());
    }
}
