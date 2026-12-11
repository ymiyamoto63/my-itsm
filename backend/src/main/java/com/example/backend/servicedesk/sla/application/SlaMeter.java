package com.example.backend.servicedesk.sla.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.application.SlaClocks;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.sla.domain.MetricClock;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.PlanSla;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import com.example.backend.servicedesk.sla.domain.SlaReadings;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class SlaMeter implements SlaClocks {

    private final ItServices itServices;
    private final BusinessCalendars calendars;
    private final SlaMetrics metrics;
    private final RequestActivities activities;
    private final PlanSlaStore plans;
    private final SlaResults results;
    private final ServiceRequests requests;
    private final Clock clock;

    SlaMeter(
            ItServices itServices,
            BusinessCalendars calendars,
            SlaMetrics metrics,
            RequestActivities activities,
            PlanSlaStore plans,
            SlaResults results,
            ServiceRequests requests,
            Clock clock) {
        this.clock = clock;
        this.itServices = itServices;
        this.calendars = calendars;
        this.metrics = metrics;
        this.activities = activities;
        this.plans = plans;
        this.results = results;
        this.requests = requests;
    }

    private record Settings(
            List<SlaMetric> metrics, Map<RequestTypeId, MetricGoals> typeGoals, BusinessCalendar calendar) {

        List<MetricClock> measure(ServiceRequest request, PlanSla plan, List<Activity> history, Instant now) {
            RequestTypeId type = request.requestTypeId();
            MetricGoals forType = type == null ? MetricGoals.NONE : typeGoals.getOrDefault(type, MetricGoals.NONE);
            BusinessCalendar measuredIn = plan.calendarOver(calendar);
            return metrics.stream()
                    .flatMap(metric -> plan
                            .goals()
                            .applyTo(forType.applyTo(metric))
                            .measure(request, history, measuredIn, now)
                            .map(measured -> new MetricClock(Objects.requireNonNull(metric.id()), measured))
                            .stream())
                    .toList();
        }

        Set<SlaMetricId> ids() {
            return metrics.stream()
                    .map(metric -> Objects.requireNonNull(metric.id()))
                    .collect(Collectors.toSet());
        }
    }

    @Override
    public Map<RequestKey, List<SlaClock>> measure(List<ServiceRequest> requests) {
        Instant now = clock.instant();
        List<RequestId> ids = requests.stream().map(ServiceRequest::id).toList();
        Map<RequestId, List<Activity>> histories = activities.findByRequests(ids);
        Map<RequestId, PlanSla> planSlas = plans.findFor(ids);
        Map<RequestId, List<MetricClock>> kept = results.findFor(ids);
        Map<ItServiceKey, Settings> settings = new HashMap<>();
        Map<RequestKey, List<SlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : requests) {
            measured.put(
                    request.key(),
                    MetricClock.preferKept(
                            settings.computeIfAbsent(request.key().itService(), this::settingsOf)
                                    .measure(
                                            request,
                                            planSlas.getOrDefault(request.id(), PlanSla.NONE),
                                            histories.getOrDefault(request.id(), List.of()),
                                            now),
                            kept.getOrDefault(request.id(), List.of()),
                            isSettled(request)));
        }
        return measured;
    }

    public SlaReadings readings(
            ItServiceKey key, List<ServiceRequest> requests, Map<RequestId, List<Activity>> histories) {
        Settings settings = settingsOf(key);
        List<RequestId> ids = requests.stream().map(ServiceRequest::id).toList();
        Map<RequestId, PlanSla> planSlas = plans.findFor(ids);
        Map<RequestId, List<MetricClock>> kept = results.findFor(ids);
        Instant now = clock.instant();
        Set<SlaMetricId> current = settings.ids();
        Set<String> names = new LinkedHashSet<>(
                settings.metrics().stream().map(SlaMetric::name).toList());
        kept.values().stream()
                .flatMap(List::stream)
                .filter(result -> !current.contains(result.metric()))
                .forEach(result -> names.add(result.clock().metric()));
        return new SlaReadings(
                List.copyOf(names),
                requests.stream()
                        .collect(Collectors.toMap(
                                ServiceRequest::key,
                                request -> MetricClock.preferKept(
                                        settings.measure(
                                                request,
                                                planSlas.getOrDefault(request.id(), PlanSla.NONE),
                                                histories.getOrDefault(request.id(), List.of()),
                                                now),
                                        kept.getOrDefault(request.id(), List.of()),
                                        isSettled(request)))));
    }

    void keepResultsOf(RequestId id, ActivityChange change) {
        requests.findById(id)
                .filter(request -> !isSettled(request) || isSettling(change))
                .ifPresent(request -> {
                    List<MetricClock> measured = settingsOf(request.key().itService())
                            .measure(
                                    request,
                                    plans.findFor(List.of(id)).getOrDefault(id, PlanSla.NONE),
                                    activities.findByRequests(List.of(id)).getOrDefault(id, List.of()),
                                    clock.instant());
                    results.keep(
                            id, measured.stream().filter(MetricClock::isStopped).toList());
                    results.forget(
                            id,
                            measured.stream()
                                    .filter(result -> !result.isStopped())
                                    .map(MetricClock::metric)
                                    .collect(Collectors.toSet()));
                });
    }

    private static boolean isSettled(ServiceRequest request) {
        return !request.status().category().isOpen();
    }

    private static boolean isSettling(ActivityChange change) {
        return change instanceof ActivityChange.StatusChanged changed
                && changed.from().category().isOpen();
    }

    private Settings settingsOf(ItServiceKey key) {
        ItServiceId itService = itServices.findByKey(key).orElseThrow().id();
        return new Settings(
                metrics.findByItService(itService), metrics.findTypeGoalsOf(itService), calendars.find(itService));
    }
}
