package com.example.backend.servicedesk.sla.domain;

import com.example.backend.platform.department.domain.BusinessCalendar;

public record PlanSla(boolean aroundTheClock, MetricGoals goals) {

    public static final PlanSla NONE = new PlanSla(false, MetricGoals.NONE);

    public BusinessCalendar calendarOver(BusinessCalendar itServiceCalendar) {
        return aroundTheClock ? BusinessCalendar.aroundTheClock(itServiceCalendar.zone()) : itServiceCalendar;
    }
}
