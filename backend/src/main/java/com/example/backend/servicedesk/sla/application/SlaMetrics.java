package com.example.backend.servicedesk.sla.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import java.util.List;
import java.util.Map;

public interface SlaMetrics {

    List<SlaMetric> findByItService(ItServiceId itService);

    void save(ItServiceId itService, List<SlaMetric> metrics);

    MetricGoals findTypeGoals(RequestTypeId type);

    Map<RequestTypeId, MetricGoals> findTypeGoalsOf(ItServiceId itService);

    void saveTypeGoals(RequestTypeId type, MetricGoals goals);
}
