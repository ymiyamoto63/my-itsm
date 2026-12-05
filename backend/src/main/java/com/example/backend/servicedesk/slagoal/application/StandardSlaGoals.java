package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.platform.itservice.domain.ItServiceCreated;
import com.example.backend.servicedesk.request.application.ItServiceSlaGoals;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardSlaGoals {

    private final ItServiceSlaGoals goals;

    StandardSlaGoals(ItServiceSlaGoals goals) {
        this.goals = goals;
    }

    @EventListener
    void give(ItServiceCreated event) {
        goals.save(event.itService().id(), SlaGoals.standard());
    }
}
