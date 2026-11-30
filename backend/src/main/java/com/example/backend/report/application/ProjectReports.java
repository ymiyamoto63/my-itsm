package com.example.backend.report.application;

import com.example.backend.project.application.BusinessCalendars;
import com.example.backend.project.application.ServiceProjects;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.ServiceProject;
import com.example.backend.report.domain.ProjectReport;
import com.example.backend.report.domain.ReportPeriod;
import com.example.backend.request.application.RequestActivities;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.request.application.SlaMeter;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.satisfaction.application.Satisfactions;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Function;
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

    public ProjectReports(
            ServiceProjects projects,
            BusinessCalendars calendars,
            ServiceRequests requests,
            RequestActivities activities,
            SlaMeter meter,
            Satisfactions satisfactions) {
        this.projects = projects;
        this.calendars = calendars;
        this.requests = requests;
        this.activities = activities;
        this.meter = meter;
        this.satisfactions = satisfactions;
    }

    @Transactional(readOnly = true)
    public ProjectReport report(ProjectKey key, ReportPeriod period) {
        return report(key, zone -> period);
    }

    @Transactional(readOnly = true)
    public ProjectReport recent(ProjectKey key, int days) {
        return report(key, zone -> ReportPeriod.lastDays(days, LocalDate.now(zone)));
    }

    private ProjectReport report(ProjectKey key, Function<ZoneId, ReportPeriod> periodIn) {
        ServiceProject project =
                projects.findByKey(key).orElseThrow(() -> new NotFoundException("no project " + key.value()));
        ZoneId zone = calendars.find(project.id()).zone();
        ReportPeriod period = periodIn.apply(zone);
        List<ServiceRequest> found = requests.findActiveInProjectBetween(key, period.start(zone), period.end(zone));
        List<RequestId> ids = found.stream().map(ServiceRequest::id).toList();
        return ProjectReport.of(
                period,
                zone,
                found,
                activities.findByRequests(ids),
                meter.measure(found),
                satisfactions.findByRequests(ids));
    }
}
