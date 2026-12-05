package com.example.backend.servicedesk.sla.application;

import com.example.backend.platform.itservice.domain.ItServiceCreated;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardSlaMetrics {

    private final SlaMetrics metrics;

    StandardSlaMetrics(SlaMetrics metrics) {
        this.metrics = metrics;
    }

    @EventListener
    void give(ItServiceCreated event) {
        metrics.save(event.itService().id(), SlaMetric.standard());
    }
}
