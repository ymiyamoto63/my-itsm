package com.example.backend.servicedesk.sla.application;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.ItServiceProcessChanged;
import com.example.backend.servicedesk.sla.domain.PlanSla;
import com.example.backend.servicedesk.sla.domain.PlanSlaEntry;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class PlanSlaBook {

    private final ItServiceAdministration itServices;
    private final PlanSlaStore store;
    private final SlaMetrics metrics;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public PlanSlaBook(
            ItServiceAdministration itServices,
            PlanSlaStore store,
            SlaMetrics metrics,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.itServices = itServices;
        this.store = store;
        this.metrics = metrics;
        this.events = events;
        this.stewards = stewards;
    }

    @Transactional(readOnly = true)
    public List<PlanSlaEntry> of(ItServiceKey key) {
        return store.findByItService(itServices.getItService(key).id());
    }

    @Transactional
    public PlanSlaEntry update(ItServiceKey key, ServicePlanId plan, PlanSla settings, User actor) {
        stewards.check(actor, key);
        ItServiceId itService = itServices.getItService(key).id();
        PlanSlaEntry before = store.find(itService, plan)
                .orElseThrow(() -> new NotFoundException("plan " + plan.value() + " is not handled by " + key.value()));
        List<SlaMetric> ofService = metrics.findByItService(itService);
        settings.goals().requireMetricsAmong(ofService);
        store.save(plan, settings);
        List<SettingChange> changes = new ArrayList<>(SettingChange.differences(
                new SettingChange("slaCalendar", calendar(before.settings()), calendar(settings))));
        changes.addAll(SlaChanges.between(ofService, before.settings().goals(), settings.goals()));
        if (!changes.isEmpty()) {
            events.publishEvent(new ItServiceProcessChanged(
                    actor, key, before.subject(), ItServiceProcessChanged.Part.SLA_GOALS, changes));
        }
        return before.with(settings);
    }

    private static String calendar(PlanSla settings) {
        return settings.aroundTheClock() ? "ALWAYS" : "SERVICE";
    }
}
