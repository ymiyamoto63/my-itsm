package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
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

    private final ItServices itServices;
    private final BusinessCalendars calendars;
    private final ItServiceSlaGoals goals;
    private final RequestActivities activities;
    private final PlanSlas plans;

    SlaMeter(
            ItServices itServices,
            BusinessCalendars calendars,
            ItServiceSlaGoals goals,
            RequestActivities activities,
            PlanSlas plans) {
        this.itServices = itServices;
        this.calendars = calendars;
        this.goals = goals;
        this.activities = activities;
        this.plans = plans;
    }

    private record ItServiceSettings(
            BusinessCalendar calendar, SlaGoals goals, Map<RequestTypeId, SlaGoals> typeGoals) {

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
        Map<ItServiceKey, ItServiceSettings> settings = new HashMap<>();
        Map<RequestKey, List<SlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : requests) {
            ItServiceSettings itService = settings.computeIfAbsent(request.key().itService(), this::settingsOf);
            PlanSla plan = planSlas.getOrDefault(request.id(), PlanSla.NONE);
            measured.put(
                    request.key(),
                    SlaClock.measure(
                            request,
                            histories.getOrDefault(request.id(), List.of()),
                            itService.goalsFor(request).overriddenBy(plan.goals()),
                            plan.calendarOver(itService.calendar()),
                            now));
        }
        return measured;
    }

    private ItServiceSettings settingsOf(ItServiceKey key) {
        ItServiceId id = itServices.findByKey(key).orElseThrow().id();
        return new ItServiceSettings(calendars.find(id), goals.find(id), goals.findTypeGoals(id));
    }
}
