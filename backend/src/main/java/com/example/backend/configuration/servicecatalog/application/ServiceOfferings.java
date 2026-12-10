package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntryChanged;
import com.example.backend.configuration.servicecatalog.domain.CatalogPlan;
import com.example.backend.configuration.servicecatalog.domain.ServiceOffering;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionDraft;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlan;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.HashSet;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ServiceOfferings {

    private final CatalogEntries services;
    private final ServicePlans plans;
    private final ServiceOptions options;
    private final ItServiceStewards stewards;
    private final ApplicationEventPublisher events;

    public ServiceOfferings(
            CatalogEntries services,
            ServicePlans plans,
            ServiceOptions options,
            ItServiceStewards stewards,
            ApplicationEventPublisher events) {
        this.stewards = stewards;
        this.services = services;
        this.plans = plans;
        this.options = options;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public ServiceOffering of(ItServiceId service) {
        var _ = existing(service);
        return offering(service);
    }

    @Transactional(readOnly = true)
    public List<CatalogPlan> allPlans() {
        return plans.findAll();
    }

    @Transactional
    public ServiceOffering addPlan(ItServiceId id, ServicePlanDraft draft, User actor) {
        CatalogEntry service = existing(id);
        stewards.check(actor, service.key());
        ServiceOffering before = offering(id);
        if (before.plans().size() >= ServiceOffering.MAX_PLANS) {
            throw new InvalidInputException("a service has at most " + ServiceOffering.MAX_PLANS + " plans");
        }
        offered(before, draft);
        plans.insert(id, draft);
        publish(
                actor,
                service,
                draft.name(),
                SettingChange.differences(
                        new SettingChange("plan", "", draft.name()),
                        new SettingChange("description", "", draft.description()),
                        new SettingChange("options", "", before.optionNames(draft.options())),
                        new SettingChange("availabilityTarget", "", targetText(draft))));
        return offering(id);
    }

    @Transactional
    public ServiceOffering changePlan(ServicePlanId id, ServicePlanDraft draft, User actor) {
        ServicePlan plan = existing(id);
        CatalogEntry service = existing(plan.service());
        stewards.check(actor, service.key());
        ServiceOffering offering = offering(plan.service());
        offered(offering, draft);
        plans.update(id, draft);
        ServicePlanDraft before = plan.draft();
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("plan", before.name(), draft.name()),
                new SettingChange("description", before.description(), draft.description()),
                new SettingChange(
                        "options", offering.optionNames(before.options()), offering.optionNames(draft.options())),
                new SettingChange("availabilityTarget", targetText(before), targetText(draft)));
        if (!changes.isEmpty()) {
            publish(actor, service, draft.name(), changes);
        }
        return offering(plan.service());
    }

    @Transactional
    public ServiceOffering deletePlan(ServicePlanId id, User actor) {
        ServicePlan plan = existing(id);
        CatalogEntry service = existing(plan.service());
        stewards.check(actor, service.key());
        if (offering(plan.service()).plans().size() == 1) {
            throw new ConflictException("a service keeps at least one plan");
        }
        plans.delete(id);
        publish(
                actor,
                service,
                plan.draft().name(),
                List.of(new SettingChange("plan", plan.draft().name(), "")));
        return offering(plan.service());
    }

    @Transactional
    public ServiceOffering reorderPlans(ItServiceId id, List<ServicePlanId> lowestFirst, User actor) {
        CatalogEntry service = existing(id);
        stewards.check(actor, service.key());
        ServiceOffering before = offering(id);
        List<ServicePlanId> current =
                before.plans().stream().map(ServicePlan::id).toList();
        if (lowestFirst.size() != current.size() || !new HashSet<>(lowestFirst).equals(new HashSet<>(current))) {
            throw new InvalidInputException("the order must list every plan of the service once");
        }
        plans.reorder(lowestFirst);
        ServiceOffering after = offering(id);
        if (!after.lineup().equals(before.lineup())) {
            events.publishEvent(new CatalogEntryChanged(
                    actor, service.name(), List.of(new SettingChange("planOrder", before.lineup(), after.lineup()))));
        }
        return after;
    }

    @Transactional
    public ServiceOffering addOption(ItServiceId id, ServiceOptionDraft draft, User actor) {
        CatalogEntry service = existing(id);
        stewards.check(actor, service.key());
        if (offering(id).options().size() >= ServiceOffering.MAX_OPTIONS) {
            throw new InvalidInputException("a service has at most " + ServiceOffering.MAX_OPTIONS + " options");
        }
        options.insert(id, draft);
        publish(
                actor,
                service,
                draft.name(),
                SettingChange.differences(
                        new SettingChange("option", "", draft.name()),
                        new SettingChange("description", "", draft.description())));
        return offering(id);
    }

    @Transactional
    public ServiceOffering changeOption(ServiceOptionId id, ServiceOptionDraft draft, User actor) {
        ServiceOption option = existing(id);
        CatalogEntry service = existing(option.service());
        stewards.check(actor, service.key());
        options.update(id, draft);
        ServiceOptionDraft before = option.draft();
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("option", before.name(), draft.name()),
                new SettingChange("description", before.description(), draft.description()));
        if (!changes.isEmpty()) {
            publish(actor, service, draft.name(), changes);
        }
        return offering(option.service());
    }

    @Transactional
    public ServiceOffering deleteOption(ServiceOptionId id, User actor) {
        ServiceOption option = existing(id);
        CatalogEntry service = existing(option.service());
        stewards.check(actor, service.key());
        options.delete(id);
        publish(
                actor,
                service,
                option.draft().name(),
                List.of(new SettingChange("option", option.draft().name(), "")));
        return offering(option.service());
    }

    private static void offered(ServiceOffering offering, ServicePlanDraft draft) {
        if (!offering.offers(draft.options())) {
            throw new InvalidInputException("a plan includes only options of its service");
        }
    }

    private ServiceOffering offering(ItServiceId service) {
        return new ServiceOffering(plans.findByService(service), options.findByService(service));
    }

    private void publish(User actor, CatalogEntry service, String item, List<SettingChange> changes) {
        events.publishEvent(new CatalogEntryChanged(actor, service.name() + " / " + item, changes));
    }

    private CatalogEntry existing(ItServiceId id) {
        return services.find(id).orElseThrow(() -> new NotFoundException("no service " + id.value()));
    }

    private static String targetText(ServicePlanDraft draft) {
        AvailabilityTarget target = draft.availabilityTarget();
        return target == null ? "" : target.percent().toPlainString();
    }

    private ServicePlan existing(ServicePlanId id) {
        return plans.find(id).orElseThrow(() -> new NotFoundException("no plan " + id.value()));
    }

    private ServiceOption existing(ServiceOptionId id) {
        return options.find(id).orElseThrow(() -> new NotFoundException("no option " + id.value()));
    }
}
