package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.supportdesk.application.BusinessCalendars;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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

    private final SupportDesks supportDesks;
    private final BusinessCalendars calendars;
    private final SupportDeskSlaGoals goals;
    private final RequestActivities activities;
    private final PlanSlas plans;

    SlaMeter(
            SupportDesks supportDesks,
            BusinessCalendars calendars,
            SupportDeskSlaGoals goals,
            RequestActivities activities,
            PlanSlas plans) {
        this.supportDesks = supportDesks;
        this.calendars = calendars;
        this.goals = goals;
        this.activities = activities;
        this.plans = plans;
    }

    private record SupportDeskSettings(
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
        Map<SupportDeskKey, SupportDeskSettings> settings = new HashMap<>();
        Map<RequestKey, List<SlaClock>> measured = new LinkedHashMap<>();
        for (ServiceRequest request : requests) {
            SupportDeskSettings supportDesk =
                    settings.computeIfAbsent(request.key().supportDesk(), this::settingsOf);
            PlanSla plan = planSlas.getOrDefault(request.id(), PlanSla.NONE);
            measured.put(
                    request.key(),
                    SlaClock.measure(
                            request,
                            histories.getOrDefault(request.id(), List.of()),
                            supportDesk.goalsFor(request).overriddenBy(plan.goals()),
                            plan.calendarOver(supportDesk.calendar()),
                            now));
        }
        return measured;
    }

    private SupportDeskSettings settingsOf(SupportDeskKey key) {
        SupportDeskId id = supportDesks.findByKey(key).orElseThrow().id();
        return new SupportDeskSettings(calendars.find(id), goals.find(id), goals.findTypeGoals(id));
    }
}
