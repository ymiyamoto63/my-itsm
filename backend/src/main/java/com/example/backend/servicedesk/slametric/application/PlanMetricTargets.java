package com.example.backend.servicedesk.slametric.application;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.slametric.domain.PlanMetricGoals;
import java.util.Collection;
import java.util.Map;

public interface PlanMetricTargets {

    Map<RequestId, PlanMetricGoals> metricGoalsFor(Collection<RequestId> requests);
}
