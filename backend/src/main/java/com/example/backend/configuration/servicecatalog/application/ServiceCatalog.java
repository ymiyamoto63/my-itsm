package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntryChanged;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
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

    private final CatalogEntries services;
    private final ItServiceStewards stewards;
    private final AgentScope scope;
    private final ApplicationEventPublisher events;

    public ServiceCatalog(
            CatalogEntries services, ItServiceStewards stewards, AgentScope scope, ApplicationEventPublisher events) {
        this.services = services;
        this.stewards = stewards;
        this.scope = scope;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<CatalogEntry> list(User viewer) {
        Set<ItServiceKey> closed = scope.closedTo(viewer);
        return services.findAll().stream()
                .filter(service -> !closed.contains(service.key()))
                .toList();
    }

    @Transactional
    public CatalogEntry changeTier(ItServiceId id, ServiceTier tier, User actor) {
        CatalogEntry before = existing(id);
        stewards.check(actor, before.key());
        if (before.tier() != tier) {
            services.changeTier(id, tier);
            events.publishEvent(new CatalogEntryChanged(
                    actor,
                    before.name(),
                    List.of(new SettingChange("tier", before.tier().name(), tier.name()))));
        }
        return existing(id);
    }

    private CatalogEntry existing(ItServiceId id) {
        return services.find(id).orElseThrow(() -> new NotFoundException("no service " + id.value()));
    }
}
