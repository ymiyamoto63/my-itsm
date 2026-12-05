package com.example.backend.servicedesk.slagoal.application;

import com.example.backend.platform.project.domain.ProjectCreated;
import com.example.backend.servicedesk.request.application.ProjectSlaGoals;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardSlaGoals {

    private final ProjectSlaGoals goals;

    StandardSlaGoals(ProjectSlaGoals goals) {
        this.goals = goals;
    }

    @EventListener
    void give(ProjectCreated event) {
        goals.save(event.project().id(), SlaGoals.standard());
    }
}
