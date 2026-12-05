package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceChanged;
import com.example.backend.configuration.servicecatalog.domain.ItServiceDraft;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.example.backend.configuration.servicecatalog.domain.SupportDesk;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class ServiceCatalog {

    public static final int MAX_SERVICES = 200;

    private final ItServices services;
    private final ServicePlans plans;
    private final Users users;
    private final SupportDesks supportDesks;
    private final ApplicationEventPublisher events;

    public ServiceCatalog(
            ItServices services,
            ServicePlans plans,
            Users users,
            SupportDesks supportDesks,
            ApplicationEventPublisher events) {
        this.services = services;
        this.plans = plans;
        this.users = users;
        this.supportDesks = supportDesks;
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
        ownable(draft);
        handledBy(draft);
        ItServiceId id = services.insert(draft);
        plans.insert(id, ServicePlanDraft.standard());
        ItService created = existing(id);
        publish(actor, created, ItServiceChanged.Kind.CREATED, changes(null, created));
        return created;
    }

    @Transactional
    public ItService change(ItServiceId id, ItServiceDraft draft, User actor) {
        ItService before = existing(id);
        if (!Objects.equals(ownerOf(before), draft.owner())) {
            ownable(draft);
        }
        handledBy(draft);
        services.update(id, draft);
        ItService after = existing(id);
        List<SettingChange> changes = changes(before, after);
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

    private static @Nullable UserId ownerOf(ItService service) {
        Participant owner = service.owner();
        return owner == null ? null : owner.id();
    }

    private void ownable(ItServiceDraft draft) {
        UserId owner = draft.owner();
        if (owner != null
                && users.findById(owner).filter(user -> user.role().isStaff()).isEmpty()) {
            throw new InvalidInputException("the owner of a service must be an agent or an admin");
        }
    }

    private void handledBy(ItServiceDraft draft) {
        SupportDeskKey supportDesk = draft.supportDesk();
        if (supportDesk != null && supportDesks.findByKey(supportDesk).isEmpty()) {
            throw new InvalidInputException("no supportDesk " + supportDesk.value());
        }
    }

    private static List<SettingChange> changes(@Nullable ItService before, ItService after) {
        return SettingChange.differences(
                new SettingChange(
                        "name",
                        before == null ? "" : before.draft().name(),
                        after.draft().name()),
                new SettingChange(
                        "description",
                        before == null ? "" : before.draft().description(),
                        after.draft().description()),
                new SettingChange(
                        "tier",
                        before == null ? "" : before.draft().tier().name(),
                        after.draft().tier().name()),
                new SettingChange("owner", before == null ? "" : ownerName(before), ownerName(after)),
                new SettingChange(
                        "supportDesk", before == null ? "" : supportDeskName(before), supportDeskName(after)));
    }

    private static String ownerName(ItService service) {
        Participant owner = service.owner();
        return owner == null ? "" : owner.displayName();
    }

    private static String supportDeskName(ItService service) {
        SupportDesk supportDesk = service.supportDesk();
        return supportDesk == null ? "" : supportDesk.name();
    }

    private void publish(User actor, ItService service, ItServiceChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new ItServiceChanged(actor, service.draft().name(), kind, changes));
    }

    private ItService existing(ItServiceId id) {
        return services.find(id).orElseThrow(() -> new NotFoundException("no service " + id.value()));
    }
}
