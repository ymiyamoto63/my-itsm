package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.workflow.domain.ItServiceProcessChanged;
import com.example.backend.servicedesk.request.application.ItServiceSlaGoals;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class SlaGoalBook {

    private final ItServiceAdministration itServices;
    private final ItServiceSlaGoals goals;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public SlaGoalBook(
            ItServiceAdministration itServices,
            ItServiceSlaGoals goals,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.goals = goals;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public SlaGoals goals(ItServiceKey key) {
        return goals.find(itServices.getItService(key).id());
    }

    @Transactional
    public SlaGoals updateGoals(ItServiceKey key, SlaGoals updated, User actor) {
        stewards.check(actor, key);
        ItServiceId itService = itServices.getItService(key).id();
        SlaGoals before = goals.find(itService);
        goals.save(itService, updated);
        record(actor, key, null, before, updated);
        return updated;
    }

    @Transactional(readOnly = true)
    public SlaGoals typeGoals(ItServiceKey key, RequestTypeId type) {
        return goals.findForType(itServices.getRequestType(key, type).id());
    }

    @Transactional
    public SlaGoals updateTypeGoals(ItServiceKey key, RequestTypeId type, SlaGoals updated, User actor) {
        stewards.check(actor, key);
        RequestType requestType = itServices.getRequestType(key, type);
        SlaGoals before = goals.findForType(requestType.id());
        goals.saveForType(requestType.id(), updated);
        record(actor, key, requestType.name(), before, updated);
        return updated;
    }

    private void record(User actor, ItServiceKey key, @Nullable String requestType, SlaGoals before, SlaGoals after) {
        List<SettingChange> changes = GoalChanges.between(before, after);
        if (!changes.isEmpty()) {
            events.publishEvent(new ItServiceProcessChanged(
                    actor, key, requestType, ItServiceProcessChanged.Part.SLA_GOALS, changes));
        }
    }
}
