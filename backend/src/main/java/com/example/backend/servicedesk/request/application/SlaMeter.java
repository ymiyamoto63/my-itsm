package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.project.application.BusinessCalendars;
import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.BusinessCalendar;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.PlanSla;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SlaMeter {

    private final ServiceProjects projects;
    private final BusinessCalendars calendars;
    private final ProjectSlaGoals goals;
    private final RequestActivities activities;
    private final PlanSlas plans;

    SlaMeter(
            ServiceProjects projects,
            BusinessCalendars calendars,
            ProjectSlaGoals goals,
            RequestActivities activities,
            PlanSlas plans) {
        this.projects = projects;
        this.calendars = calendars;
        this.goals = goals;
        this.activities = activities;
        this.plans = plans;
    }

    private record ProjectSettings(BusinessCalendar calendar, SlaGoals goals, Map<RequestTypeId, SlaGoals> typeGoals) {

        SlaGoals goalsFor(ServiceRequest request) {
            RequestTypeId type = request.requestTypeId();
            return type == null ? goals : goals.overriddenBy(typeGoals.getOrDefault(type, SlaGoals.NONE));
        }
    }

    public Map<RequestKey, List<SlaClock>> measure(List<ServiceRequest> requests) {
        Instant now = Instant.now();
        List<RequestId> ids = requests.stream().map(ServiceRequest::id).toList();
        Map<RequestId, List<Activity>> histories = activities.findByRequests(ids);
        Map<RequestId, PlanSla> planSlas = plans.findFor(ids);
        Map<ProjectKey, ProjectSettings> settings = new HashMap<>();
        Map<RequestKey, List<SlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : requests) {
            ProjectSettings project = settings.computeIfAbsent(request.key().project(), this::settingsOf);
            PlanSla plan = planSlas.getOrDefault(request.id(), PlanSla.NONE);
            measured.put(
                    request.key(),
                    SlaClock.measure(
                            request,
                            histories.getOrDefault(request.id(), List.of()),
                            project.goalsFor(request).overriddenBy(plan.goals()),
                            plan.calendarOver(project.calendar()),
                            now));
        }
        return measured;
    }

    private ProjectSettings settingsOf(ProjectKey key) {
        ProjectId id = projects.findByKey(key).orElseThrow().id();
        return new ProjectSettings(calendars.find(id), goals.find(id), goals.findTypeGoals(id));
    }
}
