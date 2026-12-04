package com.example.backend.analytics.report.application;

import com.example.backend.analytics.report.domain.ProjectReport;
import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.analytics.report.domain.ReportRange;
import com.example.backend.itsm.change.application.ChangeDesk;
import com.example.backend.platform.project.application.BusinessCalendars;
import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.BusinessCalendar;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.application.SlaMeter;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.satisfaction.application.Satisfactions;
import com.example.backend.servicedesk.slametric.application.CustomSlaBook;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ProjectReports {

    private final ServiceProjects projects;
    private final BusinessCalendars calendars;
    private final ServiceRequests requests;
    private final RequestActivities activities;
    private final SlaMeter meter;
    private final Satisfactions satisfactions;
    private final CustomSlaBook customSla;
    private final ChangeDesk changeDesk;

    public ProjectReports(
            ServiceProjects projects,
            BusinessCalendars calendars,
            ServiceRequests requests,
            RequestActivities activities,
            SlaMeter meter,
            Satisfactions satisfactions,
            CustomSlaBook customSla,
            ChangeDesk changeDesk) {
        this.projects = projects;
        this.calendars = calendars;
        this.requests = requests;
        this.activities = activities;
        this.meter = meter;
        this.satisfactions = satisfactions;
        this.customSla = customSla;
        this.changeDesk = changeDesk;
    }

    @Transactional(readOnly = true)
    public ProjectReport report(ProjectKey key, ReportRange range) {
        ServiceProject project =
                projects.findByKey(key).orElseThrow(() -> new NotFoundException("no project " + key.value()));
        BusinessCalendar calendar = calendars.find(project.id());
        ZoneId zone = calendar.zone();
        ReportPeriod period = switch (range) {
            case ReportRange.Recent recent -> ReportPeriod.lastDays(recent.days(), LocalDate.now(zone));
            case ReportRange.Between between -> between.period();
        };
        List<ServiceRequest> found = requests.findActiveInProjectBetween(key, period.start(zone), period.end(zone));
        List<RequestId> ids = found.stream().map(ServiceRequest::id).toList();
        Map<RequestId, List<Activity>> histories = activities.findByRequests(ids);
        return ProjectReport.of(
                period,
                calendar,
                found,
                histories,
                meter.measure(found),
                customSla.measureAll(key, found, histories),
                changeDesk.resultsOf(ids),
                satisfactions.findByRequests(ids));
    }
}
