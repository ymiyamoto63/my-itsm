package com.example.backend.servicedesk.sla.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.SlaClocks;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.PlanSla;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import com.example.backend.servicedesk.sla.domain.SlaReadings;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class SlaMeter implements SlaClocks {

    private final ItServices itServices;
    private final BusinessCalendars calendars;
    private final SlaMetrics metrics;
    private final RequestActivities activities;
    private final PlanSlaStore plans;
    private final Clock clock;

    SlaMeter(
            ItServices itServices,
            BusinessCalendars calendars,
            SlaMetrics metrics,
            RequestActivities activities,
            PlanSlaStore plans,
            Clock clock) {
        this.clock = clock;
        this.itServices = itServices;
        this.calendars = calendars;
        this.metrics = metrics;
        this.activities = activities;
        this.plans = plans;
    }

    private record Settings(
            List<SlaMetric> metrics, Map<RequestTypeId, MetricGoals> typeGoals, BusinessCalendar calendar) {

        List<SlaClock> measure(ServiceRequest request, PlanSla plan, List<Activity> history, Instant now) {
            RequestTypeId type = request.requestTypeId();
            MetricGoals forType = type == null ? MetricGoals.NONE : typeGoals.getOrDefault(type, MetricGoals.NONE);
            BusinessCalendar measuredIn = plan.calendarOver(calendar);
            return metrics.stream()
                    .map(metric -> plan.goals().applyTo(forType.applyTo(metric)))
                    .map(metric -> metric.measure(request, history, measuredIn, now))
                    .flatMap(Optional::stream)
                    .toList();
        }
    }

    @Override
    public Map<RequestKey, List<SlaClock>> measure(List<ServiceRequest> requests) {
        Instant now = clock.instant();
        List<RequestId> ids = requests.stream().map(ServiceRequest::id).toList();
        Map<RequestId, List<Activity>> histories = activities.findByRequests(ids);
        Map<RequestId, PlanSla> planSlas = plans.findFor(ids);
        Map<ItServiceKey, Settings> settings = new HashMap<>();
        Map<RequestKey, List<SlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : requests) {
            measured.put(
                    request.key(),
                    settings.computeIfAbsent(request.key().itService(), this::settingsOf)
                            .measure(
                                    request,
                                    planSlas.getOrDefault(request.id(), PlanSla.NONE),
                                    histories.getOrDefault(request.id(), List.of()),
                                    now));
        }
        return measured;
    }

    public SlaReadings readings(
            ItServiceKey key, List<ServiceRequest> requests, Map<RequestId, List<Activity>> histories) {
        Settings settings = settingsOf(key);
        Map<RequestId, PlanSla> planSlas =
                plans.findFor(requests.stream().map(ServiceRequest::id).toList());
        Instant now = clock.instant();
        return new SlaReadings(
                settings.metrics().stream().map(SlaMetric::name).toList(),
                requests.stream()
                        .collect(Collectors.toMap(
                                ServiceRequest::key,
                                request -> settings.measure(
                                        request,
                                        planSlas.getOrDefault(request.id(), PlanSla.NONE),
                                        histories.getOrDefault(request.id(), List.of()),
                                        now))));
    }

    private Settings settingsOf(ItServiceKey key) {
        ItServiceId itService = itServices.findByKey(key).orElseThrow().id();
        return new Settings(
                metrics.findByItService(itService), metrics.findTypeGoalsOf(itService), calendars.find(itService));
    }
}
