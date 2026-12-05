package com.example.backend.servicedesk.sla.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.workflow.domain.ItServiceProcessChanged;
import com.example.backend.servicedesk.sla.domain.MetricGoals;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class SlaBook {

    public static final int MAX_METRICS = 7;

    private final ItServiceAdministration itServices;
    private final SlaMetrics metrics;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public SlaBook(
            ItServiceAdministration itServices,
            SlaMetrics metrics,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.itServices = itServices;
        this.metrics = metrics;
        this.events = events;
        this.stewards = stewards;
    }

    @Transactional(readOnly = true)
    public List<SlaMetric> list(ItServiceKey key) {
        return metrics.findByItService(itServices.getItService(key).id());
    }

    @Transactional
    public List<SlaMetric> replace(ItServiceKey key, List<SlaMetric> updated, User actor) {
        stewards.check(actor, key);
        if (updated.size() > MAX_METRICS) {
            throw new InvalidInputException("a service has at most " + MAX_METRICS + " SLA metrics");
        }
        if (updated.stream().map(SlaMetric::name).distinct().count() != updated.size()) {
            throw new InvalidInputException("SLA metric names must be unique");
        }
        ItServiceId itService = itServices.getItService(key).id();
        List<SlaMetric> before = metrics.findByItService(itService);
        Set<SlaMetricId> known = idsOf(before);
        List<SlaMetricId> kept =
                updated.stream().map(SlaMetric::id).filter(Objects::nonNull).toList();
        if (!known.containsAll(kept) || Set.copyOf(kept).size() != kept.size()) {
            throw new InvalidInputException("SLA metrics may only keep metrics of " + key.value());
        }
        metrics.save(itService, updated);
        List<SlaMetric> after = metrics.findByItService(itService);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("slaMetrics", SlaChanges.describe(before), SlaChanges.describe(after)));
        if (!changes.isEmpty()) {
            events.publishEvent(
                    new ItServiceSettingChanged(actor, key, ItServiceSetting.SLA_METRICS_CHANGED, null, changes));
        }
        return after;
    }

    @Transactional(readOnly = true)
    public MetricGoals typeGoals(ItServiceKey key, RequestTypeId type) {
        return metrics.findTypeGoals(itServices.getRequestType(key, type).id());
    }

    @Transactional
    public MetricGoals updateTypeGoals(ItServiceKey key, RequestTypeId type, MetricGoals updated, User actor) {
        stewards.check(actor, key);
        RequestType requestType = itServices.getRequestType(key, type);
        List<SlaMetric> ofService =
                metrics.findByItService(itServices.getItService(key).id());
        updated.requireMetricsAmong(ofService);
        MetricGoals before = metrics.findTypeGoals(requestType.id());
        metrics.saveTypeGoals(requestType.id(), updated);
        List<SettingChange> changes = SlaChanges.between(ofService, before, updated);
        if (!changes.isEmpty()) {
            events.publishEvent(new ItServiceProcessChanged(
                    actor, key, requestType.name(), ItServiceProcessChanged.Part.SLA_GOALS, changes));
        }
        return updated;
    }

    private static Set<SlaMetricId> idsOf(List<SlaMetric> metrics) {
        return metrics.stream().map(SlaMetric::id).filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
