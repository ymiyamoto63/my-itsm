package com.example.backend.servicedesk.slagoal.domain;

import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.servicedesk.slametric.domain.PlanMetricGoals;

public record PlanSlaSettings(boolean aroundTheClock, SlaGoals goals, PlanMetricGoals metricGoals) {

    public static final PlanSlaSettings NONE = new PlanSlaSettings(false, SlaGoals.NONE, PlanMetricGoals.NONE);
}
