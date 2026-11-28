package com.example.backend.request.application;

import com.example.backend.project.application.BusinessCalendars;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.BusinessCalendar;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.SlaClock;
import com.example.backend.request.domain.SlaGoals;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceLevels {

    public static final int MAX_REQUESTS = 200;

    private final ProjectAdministration projects;
    private final BusinessCalendars calendars;
    private final ProjectSlaGoals goals;
    private final ServiceRequests requests;
    private final RequestActivities activities;

    public ServiceLevels(
            ProjectAdministration projects,
            BusinessCalendars calendars,
            ProjectSlaGoals goals,
            ServiceRequests requests,
            RequestActivities activities) {
        this.projects = projects;
        this.calendars = calendars;
        this.goals = goals;
        this.requests = requests;
        this.activities = activities;
    }

    private record ProjectSettings(BusinessCalendar calendar, SlaGoals goals) {}

    @StaffOnly
    @Transactional(readOnly = true)
    public Map<RequestKey, List<SlaClock>> measure(List<RequestKey> keys) {
        if (keys.size() > MAX_REQUESTS) {
            throw new InvalidInputException("SLAs can be measured for at most " + MAX_REQUESTS + " requests at once");
        }
        Instant now = Instant.now();
        List<ServiceRequest> found = requests.findByKeys(keys);
        Map<RequestId, List<Activity>> histories =
                activities.findByRequests(found.stream().map(ServiceRequest::id).toList());
        Map<ProjectKey, ProjectSettings> settings = new HashMap<>();
        Map<RequestKey, List<SlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : found) {
            ProjectSettings project = settings.computeIfAbsent(request.key().project(), this::settingsOf);
            measured.put(
                    request.key(),
                    SlaClock.measure(
                            request,
                            histories.getOrDefault(request.id(), List.of()),
                            project.goals(),
                            project.calendar(),
                            now));
        }
        return measured;
    }

    private ProjectSettings settingsOf(ProjectKey key) {
        ProjectId id = projects.getProject(key).id();
        return new ProjectSettings(calendars.find(id), goals.find(id));
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public SlaGoals goals(ProjectKey key) {
        return goals.find(projects.getProject(key).id());
    }

    @AdminOnly
    @Transactional
    public SlaGoals updateGoals(ProjectKey key, SlaGoals updated) {
        goals.save(projects.getProject(key).id(), updated);
        return updated;
    }
}
