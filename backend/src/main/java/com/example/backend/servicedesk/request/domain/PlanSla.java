package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.supportdesk.domain.BusinessCalendar;

public record PlanSla(SlaGoals goals, boolean aroundTheClock) {

    public static final PlanSla NONE = new PlanSla(SlaGoals.NONE, false);

    public BusinessCalendar calendarOver(BusinessCalendar supportDeskCalendar) {
        return aroundTheClock ? BusinessCalendar.aroundTheClock(supportDeskCalendar.zone()) : supportDeskCalendar;
    }
}
