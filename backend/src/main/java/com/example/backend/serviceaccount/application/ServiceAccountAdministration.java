package com.example.backend.serviceaccount.application;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.serviceaccount.domain.Place;
import com.example.backend.serviceaccount.domain.PlaceId;
import com.example.backend.serviceaccount.domain.PlaceKind;
import com.example.backend.serviceaccount.domain.ServiceAccount;
import com.example.backend.serviceaccount.domain.ServiceAccountChanged;
import com.example.backend.serviceaccount.domain.UnitName;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class ServiceAccountAdministration {

    private final ServiceAccounts accounts;
    private final Users users;
    private final ApplicationEventPublisher events;

    public ServiceAccountAdministration(ServiceAccounts accounts, Users users, ApplicationEventPublisher events) {
        this.accounts = accounts;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ServiceAccount> list() {
        return accounts.findAll();
    }

    @Transactional
    public ServiceAccount create(UnitName name, Optional<PlaceId> site, Optional<PlaceId> department, User actor) {
        ServiceAccount created = accounts.insert(
                name, requirePlace(PlaceKind.SITE, site), requirePlace(PlaceKind.DEPARTMENT, department));
        publish(actor, created.name(), ServiceAccountChanged.Kind.CREATED, List.of());
        return created;
    }

    @Transactional
    public ServiceAccount update(
            ServiceAccountId id, UnitName name, Optional<PlaceId> site, Optional<PlaceId> department, User actor) {
        ServiceAccount before = get(id);
        accounts.update(id, name, requirePlace(PlaceKind.SITE, site), requirePlace(PlaceKind.DEPARTMENT, department));
        ServiceAccount after = get(id);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("name", before.name(), after.name()),
                new SettingChange("site", nameOf(before.site()), nameOf(after.site())),
                new SettingChange("department", nameOf(before.department()), nameOf(after.department())));
        if (!changes.isEmpty()) {
            publish(actor, after.name(), ServiceAccountChanged.Kind.CHANGED, changes);
        }
        return after;
    }

    @Transactional
    public void delete(ServiceAccountId id, User actor) {
        ServiceAccount account = get(id);
        if (account.isDefault()) {
            throw new InvalidInputException("the default service account cannot be deleted");
        }
        accounts.delete(id);
        publish(actor, account.name(), ServiceAccountChanged.Kind.DELETED, List.of());
    }

    @Transactional(readOnly = true)
    public List<User> members(ServiceAccountId id) {
        return accounts.findMembers(get(id).id());
    }

    @Transactional
    public User addMember(ServiceAccountId id, EmailAddress email, User actor) {
        ServiceAccount account = get(id);
        User user = users.findAccountByEmail(email)
                .map(UserAccount::user)
                .orElseThrow(() -> new NotFoundException("no user " + email.value()));
        if (!accounts.findMembers(id).contains(user)) {
            accounts.addMember(id, user.id());
            publish(
                    actor,
                    account.name(),
                    ServiceAccountChanged.Kind.MEMBER_ADDED,
                    List.of(new SettingChange("member", "", user.nameWithEmail())));
        }
        return user;
    }

    @Transactional
    public void removeMember(ServiceAccountId id, UserId member, User actor) {
        ServiceAccount account = get(id);
        accounts.findMembers(id).stream()
                .filter(user -> user.id().equals(member))
                .findFirst()
                .ifPresent(user -> {
                    accounts.removeMember(id, member);
                    publish(
                            actor,
                            account.name(),
                            ServiceAccountChanged.Kind.MEMBER_REMOVED,
                            List.of(new SettingChange("member", user.nameWithEmail(), "")));
                });
    }

    @Transactional(readOnly = true)
    public List<Place> places(PlaceKind kind) {
        return accounts.places(kind);
    }

    @Transactional
    public Place addPlace(PlaceKind kind, UnitName name, User actor) {
        Place added = accounts.insertPlace(kind, name);
        publishPlace(actor, kind, added.name(), "", added.name());
        return added;
    }

    @Transactional
    public Place renamePlace(PlaceKind kind, PlaceId id, UnitName name, User actor) {
        Place before = getPlace(kind, id);
        accounts.renamePlace(kind, id, name);
        Place renamed = new Place(id, name.value());
        if (!before.equals(renamed)) {
            publishPlace(actor, kind, renamed.name(), before.name(), renamed.name());
        }
        return renamed;
    }

    @Transactional
    public void deletePlace(PlaceKind kind, PlaceId id, User actor) {
        Place place = getPlace(kind, id);
        accounts.deletePlace(kind, id);
        publishPlace(actor, kind, place.name(), place.name(), "");
    }

    private Optional<PlaceId> requirePlace(PlaceKind kind, Optional<PlaceId> id) {
        return id.map(place -> getPlace(kind, place).id());
    }

    private Place getPlace(PlaceKind kind, PlaceId id) {
        return accounts.places(kind).stream()
                .filter(place -> place.id().equals(id))
                .findFirst()
                .orElseThrow(
                        () -> new NotFoundException("no " + kind.name().toLowerCase(Locale.ROOT) + " " + id.value()));
    }

    private ServiceAccount get(ServiceAccountId id) {
        return accounts.findById(id).orElseThrow(() -> new NotFoundException("no service account " + id.value()));
    }

    private static String nameOf(@Nullable Place place) {
        return place == null ? "" : place.name();
    }

    private void publishPlace(User actor, PlaceKind kind, String subject, String before, String after) {
        publish(
                actor,
                subject,
                switch (kind) {
                    case SITE -> ServiceAccountChanged.Kind.SITES_CHANGED;
                    case DEPARTMENT -> ServiceAccountChanged.Kind.DEPARTMENTS_CHANGED;
                },
                List.of(new SettingChange("name", before, after)));
    }

    private void publish(User actor, String subject, ServiceAccountChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new ServiceAccountChanged(actor, subject, kind, changes));
    }
}
