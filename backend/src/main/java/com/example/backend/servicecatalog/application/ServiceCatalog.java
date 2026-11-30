package com.example.backend.servicecatalog.application;

import com.example.backend.identity.domain.User;
import com.example.backend.servicecatalog.domain.ItService;
import com.example.backend.servicecatalog.domain.ItServiceChanged;
import com.example.backend.servicecatalog.domain.ItServiceDraft;
import com.example.backend.servicecatalog.domain.ItServiceId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class ServiceCatalog {

    public static final int MAX_SERVICES = 200;

    private final ItServices services;
    private final ApplicationEventPublisher events;

    public ServiceCatalog(ItServices services, ApplicationEventPublisher events) {
        this.services = services;
        this.events = events;
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public List<ItService> list() {
        return services.findAll();
    }

    @Transactional
    public ItService create(ItServiceDraft draft, User actor) {
        if (services.count() >= MAX_SERVICES) {
            throw new InvalidInputException("there are at most " + MAX_SERVICES + " services");
        }
        ItService created = services.insert(draft);
        publish(actor, created, ItServiceChanged.Kind.CREATED, changes(null, draft));
        return created;
    }

    @Transactional
    public ItService change(ItServiceId id, ItServiceDraft draft, User actor) {
        ItService before = existing(id);
        ItService after = services.update(id, draft);
        List<SettingChange> changes = changes(before.draft(), draft);
        if (!changes.isEmpty()) {
            publish(actor, after, ItServiceChanged.Kind.CHANGED, changes);
        }
        return after;
    }

    @Transactional
    public void delete(ItServiceId id, User actor) {
        ItService service = existing(id);
        services.delete(id);
        publish(
                actor,
                service,
                ItServiceChanged.Kind.DELETED,
                List.of(new SettingChange("name", service.draft().name(), "")));
    }

    private static List<SettingChange> changes(@Nullable ItServiceDraft before, ItServiceDraft after) {
        return SettingChange.differences(
                new SettingChange("name", before == null ? "" : before.name(), after.name()),
                new SettingChange("description", before == null ? "" : before.description(), after.description()),
                new SettingChange(
                        "tier",
                        before == null ? "" : before.tier().name(),
                        after.tier().name()));
    }

    private void publish(User actor, ItService service, ItServiceChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new ItServiceChanged(actor, service.draft().name(), kind, changes));
    }

    private ItService existing(ItServiceId id) {
        return services.find(id).orElseThrow(() -> new NotFoundException("no service " + id.value()));
    }
}
