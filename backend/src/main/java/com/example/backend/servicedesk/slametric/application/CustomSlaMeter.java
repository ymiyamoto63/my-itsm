package com.example.backend.servicedesk.slametric.application;

import com.example.backend.platform.project.application.BusinessCalendars;
import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.BusinessCalendar;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import com.example.backend.servicedesk.slametric.domain.CustomSlaReadings;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class CustomSlaMeter {

    private final ServiceProjects projects;
    private final BusinessCalendars calendars;
    private final CustomSlaMetrics metrics;
    private final RequestActivities activities;

    CustomSlaMeter(
            ServiceProjects projects,
            BusinessCalendars calendars,
            CustomSlaMetrics metrics,
            RequestActivities activities) {
        this.projects = projects;
        this.calendars = calendars;
        this.metrics = metrics;
        this.activities = activities;
    }

    private record Settings(List<CustomSlaMetric> metrics, BusinessCalendar calendar) {

        List<CustomSlaClock> measure(ServiceRequest request, List<Activity> history, Instant now) {
            return metrics.stream()
                    .map(metric -> metric.measure(request, history, calendar, now))
                    .flatMap(Optional::stream)
                    .toList();
        }
    }

    public Map<RequestKey, List<CustomSlaClock>> measure(List<ServiceRequest> requests) {
        Instant now = Instant.now();
        Map<RequestId, List<Activity>> histories = activities.findByRequests(
                requests.stream().map(ServiceRequest::id).toList());
        Map<ProjectKey, Settings> settings = new HashMap<>();
        Map<RequestKey, List<CustomSlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : requests) {
            measured.put(
                    request.key(),
                    settings.computeIfAbsent(request.key().project(), this::settingsOf)
                            .measure(request, histories.getOrDefault(request.id(), List.of()), now));
        }
        return measured;
    }

    CustomSlaReadings readings(
            ProjectKey key, List<ServiceRequest> requests, Map<RequestId, List<Activity>> histories) {
        Settings settings = settingsOf(key);
        Instant now = Instant.now();
        return new CustomSlaReadings(
                settings.metrics().stream().map(CustomSlaMetric::name).toList(),
                requests.stream()
                        .collect(Collectors.toMap(
                                ServiceRequest::key,
                                request -> settings.measure(
                                        request, histories.getOrDefault(request.id(), List.of()), now))));
    }

    private Settings settingsOf(ProjectKey key) {
        ProjectId project = projects.findByKey(key).orElseThrow().id();
        return new Settings(metrics.findByProject(project), calendars.find(project));
    }
}
