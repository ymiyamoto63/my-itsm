package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.platform.supportdesk.domain.SupportDeskCreated;
import com.example.backend.servicedesk.request.application.SupportDeskSlaGoals;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardSlaGoals {

    private final SupportDeskSlaGoals goals;

    StandardSlaGoals(SupportDeskSlaGoals goals) {
        this.goals = goals;
    }

    @EventListener
    void give(SupportDeskCreated event) {
        goals.save(event.supportDesk().id(), SlaGoals.standard());
    }
}
