package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.project.domain.BusinessCalendar;

public record PlanSla(SlaGoals goals, boolean aroundTheClock) {

    public static final PlanSla NONE = new PlanSla(SlaGoals.NONE, false);

    public BusinessCalendar calendarOver(BusinessCalendar projectCalendar) {
        return aroundTheClock ? BusinessCalendar.aroundTheClock(projectCalendar.zone()) : projectCalendar;
    }
}
