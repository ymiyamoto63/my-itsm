package com.example.backend.servicedesk.slametric.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import java.util.List;

public interface CustomSlaMetrics {

    List<CustomSlaMetric> findByItService(ItServiceId itService);

    void replace(ItServiceId itService, List<CustomSlaMetric> metrics);
}
