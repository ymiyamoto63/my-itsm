package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.SupportDeskProcessChanged;
import com.example.backend.servicedesk.request.application.SupportDeskSlaGoals;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class SlaGoalBook {

    private final SupportDeskAdministration supportDesks;
    private final SupportDeskSlaGoals goals;
    private final ApplicationEventPublisher events;

    public SlaGoalBook(
            SupportDeskAdministration supportDesks, SupportDeskSlaGoals goals, ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.goals = goals;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public SlaGoals goals(SupportDeskKey key) {
        return goals.find(supportDesks.getSupportDesk(key).id());
    }

    @Transactional
    public SlaGoals updateGoals(SupportDeskKey key, SlaGoals updated, User actor) {
        SupportDeskId supportDesk = supportDesks.getSupportDesk(key).id();
        SlaGoals before = goals.find(supportDesk);
        goals.save(supportDesk, updated);
        record(actor, key, null, before, updated);
        return updated;
    }

    @Transactional(readOnly = true)
    public SlaGoals typeGoals(SupportDeskKey key, RequestTypeId type) {
        return goals.findForType(supportDesks.getRequestType(key, type).id());
    }

    @Transactional
    public SlaGoals updateTypeGoals(SupportDeskKey key, RequestTypeId type, SlaGoals updated, User actor) {
        RequestType requestType = supportDesks.getRequestType(key, type);
        SlaGoals before = goals.findForType(requestType.id());
        goals.saveForType(requestType.id(), updated);
        record(actor, key, requestType.name(), before, updated);
        return updated;
    }

    private void record(User actor, SupportDeskKey key, @Nullable String requestType, SlaGoals before, SlaGoals after) {
        List<SettingChange> changes = GoalChanges.between(before, after);
        if (!changes.isEmpty()) {
            events.publishEvent(new SupportDeskProcessChanged(
                    actor, key, requestType, SupportDeskProcessChanged.Part.SLA_GOALS, changes));
        }
    }
}
