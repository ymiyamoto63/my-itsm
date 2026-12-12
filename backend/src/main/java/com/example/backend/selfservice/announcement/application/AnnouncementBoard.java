package com.example.backend.selfservice.announcement.application;

import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.application.PortalAudiences;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementChanged;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import com.example.backend.selfservice.announcement.domain.AnnouncementMailed;
import com.example.backend.selfservice.announcement.domain.ServiceStatus;
import com.example.backend.selfservice.announcement.domain.StatusPage;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AnnouncementBoard {

    public static final int MAX_ANNOUNCEMENTS = 200;

    private final ItServices itServices;
    private final ItServiceAdministration administration;
    private final Announcements announcements;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final ItServiceReach reach;
    private final Organizations organizations;
    private final PortalAudiences audiences;
    private final Departments departments;
    private final ItServiceStewards stewards;

    public AnnouncementBoard(
            ItServices itServices,
            ItServiceAdministration administration,
            Announcements announcements,
            ApplicationEventPublisher events,
            Clock clock,
            ItServiceReach reach,
            Organizations organizations,
            PortalAudiences audiences,
            Departments departments,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.audiences = audiences;
        this.departments = departments;
        this.clock = clock;
        this.reach = reach;
        this.organizations = organizations;
        this.itServices = itServices;
        this.administration = administration;
        this.announcements = announcements;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Announcement> list(User actor) {
        return announcements.findAll().stream()
                .filter(announcement -> manages(actor, announcement.draft()))
                .toList();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Announcement> shownNow(User viewer, @Nullable ItServiceKey itService) {
        Instant now = clock.instant();
        return announcements
                .findFor(
                        itService == null
                                ? Set.of()
                                : Set.of(administration
                                        .getItServiceFor(viewer, itService)
                                        .id()))
                .stream()
                .filter(announcement -> announcement.isShownAt(now))
                .filter(audienceOf(viewer))
                .toList();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public StatusPage statusPage(User viewer) {
        Instant now = clock.instant();
        List<ItService> usable = administration.listItServicesFor(viewer);
        List<Announcement> found =
                announcements.findFor(usable.stream().map(ItService::id).collect(Collectors.toSet())).stream()
                        .filter(audienceOf(viewer))
                        .toList();
        Set<DepartmentId> systemDepartments = departments.findAll().stream()
                .filter(Department::administersSystem)
                .map(Department::id)
                .collect(Collectors.toSet());
        Set<ItServiceKey> aboutThisSystem = usable.stream()
                .filter(itService ->
                        systemDepartments.contains(itService.details().department()))
                .map(ItService::key)
                .collect(Collectors.toSet());
        return new StatusPage(
                shownAt(now, found, null),
                usable.stream()
                        .map(itService -> new ServiceStatus(
                                itService.key(),
                                itService.details().name(),
                                shownAt(now, found, itService.key()),
                                found.stream()
                                        .filter(announcement -> itService
                                                .key()
                                                .equals(announcement.draft().itService()))
                                        .filter(announcement -> announcement.isUpcomingAt(now))
                                        .sorted(Comparator.comparing(announcement ->
                                                announcement.draft().startsAt()))
                                        .toList()))
                        .filter(status -> !aboutThisSystem.contains(status.key()) || status.isAnnounced())
                        .sorted(Comparator.comparing(ServiceStatus::condition).reversed())
                        .toList());
    }

    private Predicate<Announcement> audienceOf(User viewer) {
        if (viewer.role().isStaff()) {
            return announcement -> true;
        }
        Memberships memberships = organizations.membershipsOf(viewer.id());
        return announcement -> announcement.isFor(memberships);
    }

    private Map<CustomerScopeId, CustomerScope> knownCustomers(User actor) {
        return reach.customerScopesOf(actor).stream()
                .collect(Collectors.toMap(CustomerScope::ref, Function.identity()));
    }

    private List<CustomerScope> customersOf(User actor, AnnouncementDraft draft) {
        Map<CustomerScopeId, CustomerScope> known = knownCustomers(actor);
        return draft.customers().stream()
                .map(customer -> {
                    CustomerScope scope = known.get(customer);
                    if (scope == null) {
                        throw new InvalidInputException("no customer " + customer.id());
                    }
                    return scope;
                })
                .toList();
    }

    private List<CustomerScope> namesOf(User actor, AnnouncementDraft draft) {
        Map<CustomerScopeId, CustomerScope> known = knownCustomers(actor);
        return draft.customers().stream()
                .map(known::get)
                .filter(Objects::nonNull)
                .toList();
    }

    private static List<Announcement> shownAt(Instant now, List<Announcement> found, @Nullable ItServiceKey itService) {
        return found.stream()
                .filter(announcement ->
                        Objects.equals(itService, announcement.draft().itService()))
                .filter(announcement -> announcement.isShownAt(now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Announcement> listed(Collection<AnnouncementId> ids) {
        return announcements.findByIds(ids);
    }

    @Transactional
    public Announcement create(AnnouncementDraft draft, User actor) {
        if (announcements.count() >= MAX_ANNOUNCEMENTS) {
            throw new InvalidInputException("there are at most " + MAX_ANNOUNCEMENTS + " announcements");
        }
        checkManages(actor, draft);
        List<CustomerScope> customers = customersOf(actor, draft);
        Announcement created = announcements.insert(scope(draft), draft);
        publish(actor, created, AnnouncementChanged.Kind.CREATED, changes(null, List.of(), draft, customers));
        return created;
    }

    @Transactional
    public Announcement change(AnnouncementId id, AnnouncementDraft draft, User actor) {
        Announcement before = existing(actor, id);
        checkManages(actor, draft);
        List<CustomerScope> customers = customersOf(actor, draft);
        List<CustomerScope> customersBefore = namesOf(actor, before.draft());
        Announcement after = announcements.update(id, scope(draft), draft);
        List<SettingChange> changes = changes(before.draft(), customersBefore, draft, customers);
        if (!changes.isEmpty()) {
            publish(actor, after, AnnouncementChanged.Kind.CHANGED, changes);
        }
        return after;
    }

    @Transactional
    public int mail(AnnouncementId id, User actor) {
        Announcement announcement = existing(actor, id);
        ItServiceKey key = announcement.draft().itService();
        if (key == null) {
            throw new InvalidInputException("only an announcement of a service is mailed");
        }
        ItService itService = itServices.findByKey(key).orElseThrow();
        Set<UserId> customers = audiences.customersOf(itService.id());
        Set<UserId> recipients = announcement.draft().customers().isEmpty()
                ? customers
                : customers.stream()
                        .filter(customer -> announcement.isFor(organizations.membershipsOf(customer)))
                        .collect(Collectors.toSet());
        announcements.markNotified(id, clock.instant());
        publish(
                actor,
                announcement,
                AnnouncementChanged.Kind.NOTIFIED,
                List.of(new SettingChange("recipients", "", recipients.size() + " 人")));
        events.publishEvent(
                new AnnouncementMailed(announcement.draft(), itService.details().name(), recipients));
        return recipients.size();
    }

    @Transactional
    public void delete(AnnouncementId id, User actor) {
        Announcement announcement = existing(actor, id);
        announcements.delete(id);
        publish(
                actor,
                announcement,
                AnnouncementChanged.Kind.DELETED,
                List.of(new SettingChange("title", announcement.draft().title(), "")));
    }

    private static List<SettingChange> changes(
            @Nullable AnnouncementDraft before,
            List<CustomerScope> customersBefore,
            AnnouncementDraft after,
            List<CustomerScope> customersAfter) {
        return SettingChange.differences(
                new SettingChange("title", before == null ? "" : before.title(), after.title()),
                new SettingChange("body", before == null ? "" : before.body(), after.body()),
                new SettingChange(
                        "tone",
                        before == null ? "" : before.tone().name(),
                        after.tone().name()),
                new SettingChange("scope", before == null ? "" : scopeName(before), scopeName(after)),
                new SettingChange("customers", namesOf(customersBefore), namesOf(customersAfter)),
                new SettingChange("period", before == null ? "" : period(before), period(after)));
    }

    private static String namesOf(List<CustomerScope> customers) {
        return customers.stream().map(CustomerScope::name).collect(Collectors.joining(", "));
    }

    private static String scopeName(AnnouncementDraft draft) {
        ItServiceKey itService = draft.itService();
        return itService == null ? "ヘルプセンター全体" : itService.value();
    }

    private static String period(AnnouncementDraft draft) {
        return draft.startsAt() + " 〜 " + Objects.toString(draft.endsAt(), "");
    }

    private void publish(
            User actor, Announcement announcement, AnnouncementChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new AnnouncementChanged(actor, announcement.draft().title(), kind, changes));
    }

    private @Nullable ItServiceId scope(AnnouncementDraft draft) {
        ItServiceKey itService = draft.itService();
        return itService == null ? null : itServiceId(itService);
    }

    private ItServiceId itServiceId(ItServiceKey key) {
        return itServices
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no itService " + key.value()))
                .id();
    }

    private Announcement existing(User actor, AnnouncementId id) {
        return announcements
                .find(id)
                .filter(announcement -> manages(actor, announcement.draft()))
                .orElseThrow(() -> new NotFoundException("no announcement " + id.value()));
    }

    private boolean manages(User actor, AnnouncementDraft draft) {
        ItServiceKey itService = draft.itService();
        return itService == null ? actor.role() == Role.ADMIN : stewards.manages(actor, itService);
    }

    private void checkManages(User actor, AnnouncementDraft draft) {
        if (!manages(actor, draft)) {
            throw new ForbiddenException(
                    "only admins and leads of the owning department manage the announcements of a service");
        }
    }
}
