package com.example.backend.servicedesk.slametric.application;

import com.example.backend.platform.supportdesk.application.BusinessCalendars;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.application.PlanSlas;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.PlanSla;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import com.example.backend.servicedesk.slametric.domain.CustomSlaReadings;
import com.example.backend.servicedesk.slametric.domain.PlanMetricGoals;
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

    private final SupportDesks supportDesks;
    private final BusinessCalendars calendars;
    private final CustomSlaMetrics metrics;
    private final RequestActivities activities;
    private final PlanSlas planSlas;
    private final PlanMetricTargets planTargets;

    CustomSlaMeter(
            SupportDesks supportDesks,
            BusinessCalendars calendars,
            CustomSlaMetrics metrics,
            RequestActivities activities,
            PlanSlas planSlas,
            PlanMetricTargets planTargets) {
        this.supportDesks = supportDesks;
        this.calendars = calendars;
        this.metrics = metrics;
        this.activities = activities;
        this.planSlas = planSlas;
        this.planTargets = planTargets;
    }

    private record Settings(List<CustomSlaMetric> metrics, BusinessCalendar calendar) {}

    private record Plans(Map<RequestId, PlanSla> slas, Map<RequestId, PlanMetricGoals> goals) {

        List<CustomSlaClock> measure(Settings settings, ServiceRequest request, List<Activity> history, Instant now) {
            PlanMetricGoals planGoals = goals.getOrDefault(request.id(), PlanMetricGoals.NONE);
            BusinessCalendar calendar =
                    slas.getOrDefault(request.id(), PlanSla.NONE).calendarOver(settings.calendar());
            return settings.metrics().stream()
                    .map(metric -> planGoals.applyTo(metric).measure(request, history, calendar, now))
                    .flatMap(Optional::stream)
                    .toList();
        }
    }

    private Plans plansOf(List<ServiceRequest> requests) {
        List<RequestId> ids = requests.stream().map(ServiceRequest::id).toList();
        return new Plans(planSlas.findFor(ids), planTargets.metricGoalsFor(ids));
    }

    public Map<RequestKey, List<CustomSlaClock>> measure(List<ServiceRequest> requests) {
        Instant now = Instant.now();
        Map<RequestId, List<Activity>> histories = activities.findByRequests(
                requests.stream().map(ServiceRequest::id).toList());
        Plans plans = plansOf(requests);
        Map<SupportDeskKey, Settings> settings = new HashMap<>();
        Map<RequestKey, List<CustomSlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : requests) {
            measured.put(
                    request.key(),
                    plans.measure(
                            settings.computeIfAbsent(request.key().supportDesk(), this::settingsOf),
                            request,
                            histories.getOrDefault(request.id(), List.of()),
                            now));
        }
        return measured;
    }

    CustomSlaReadings readings(
            SupportDeskKey key, List<ServiceRequest> requests, Map<RequestId, List<Activity>> histories) {
        Settings settings = settingsOf(key);
        Plans plans = plansOf(requests);
        Instant now = Instant.now();
        return new CustomSlaReadings(
                settings.metrics().stream().map(CustomSlaMetric::name).toList(),
                requests.stream()
                        .collect(Collectors.toMap(
                                ServiceRequest::key,
                                request -> plans.measure(
                                        settings, request, histories.getOrDefault(request.id(), List.of()), now))));
    }

    private Settings settingsOf(SupportDeskKey key) {
        SupportDeskId supportDesk = supportDesks.findByKey(key).orElseThrow().id();
        return new Settings(metrics.findBySupportDesk(supportDesk), calendars.find(supportDesk));
    }
}
