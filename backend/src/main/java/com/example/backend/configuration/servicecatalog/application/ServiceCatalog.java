package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceChanged;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.AgentScope;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ServiceCatalog {

    private final ItServices services;
    private final ServiceStewards stewards;
    private final AgentScope scope;
    private final ApplicationEventPublisher events;

    public ServiceCatalog(
            ItServices services, ServiceStewards stewards, AgentScope scope, ApplicationEventPublisher events) {
        this.services = services;
        this.stewards = stewards;
        this.scope = scope;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ItService> list(User viewer) {
        Set<SupportDeskKey> closed = scope.closedTo(viewer);
        return services.findAll().stream()
                .filter(service -> !closed.contains(service.key()))
                .toList();
    }

    @Transactional
    public ItService changeTier(ItServiceId id, ServiceTier tier, User actor) {
        ItService before = existing(id);
        stewards.check(actor, before);
        if (before.tier() != tier) {
            services.changeTier(id, tier);
            events.publishEvent(new ItServiceChanged(
                    actor,
                    before.name(),
                    List.of(new SettingChange("tier", before.tier().name(), tier.name()))));
        }
        return existing(id);
    }

    private ItService existing(ItServiceId id) {
        return services.find(id).orElseThrow(() -> new NotFoundException("no service " + id.value()));
    }
}
