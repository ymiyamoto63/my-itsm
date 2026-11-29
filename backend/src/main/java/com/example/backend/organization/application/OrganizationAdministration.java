package com.example.backend.organization.application;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.organization.domain.Organization;
import com.example.backend.organization.domain.OrganizationChanged;
import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.organization.domain.OrganizationName;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class OrganizationAdministration {

    private final Organizations organizations;
    private final Users users;
    private final ApplicationEventPublisher events;

    public OrganizationAdministration(Organizations organizations, Users users, ApplicationEventPublisher events) {
        this.organizations = organizations;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Organization> list() {
        return organizations.findAll();
    }

    @Transactional
    public Organization create(OrganizationName name, User actor) {
        Organization created = organizations.insert(name);
        publish(actor, created, OrganizationChanged.Kind.CREATED, List.of());
        return created;
    }

    @Transactional
    public Organization rename(OrganizationId id, OrganizationName name, User actor) {
        Organization before = get(id);
        organizations.rename(id, name);
        Organization renamed = new Organization(id, name.value());
        if (!before.equals(renamed)) {
            publish(
                    actor,
                    renamed,
                    OrganizationChanged.Kind.RENAMED,
                    List.of(new SettingChange("name", before.name(), renamed.name())));
        }
        return renamed;
    }

    @Transactional
    public void delete(OrganizationId id, User actor) {
        Organization organization = get(id);
        organizations.delete(id);
        publish(actor, organization, OrganizationChanged.Kind.DELETED, List.of());
    }

    @Transactional(readOnly = true)
    public List<User> members(OrganizationId id) {
        return organizations.findMembers(get(id).id());
    }

    @Transactional
    public User addMember(OrganizationId id, EmailAddress email, User actor) {
        Organization organization = get(id);
        User user = users.findAccountByEmail(email)
                .map(UserAccount::user)
                .orElseThrow(() -> new NotFoundException("no user " + email.value()));
        if (user.role() != Role.CUSTOMER) {
            throw new InvalidInputException("only customers can belong to an organization");
        }
        if (!organizations.findMembers(id).contains(user)) {
            organizations.addMember(organization.id(), user.id());
            publish(
                    actor,
                    organization,
                    OrganizationChanged.Kind.MEMBER_ADDED,
                    List.of(new SettingChange("member", "", memberName(user))));
        }
        return user;
    }

    @Transactional
    public void removeMember(OrganizationId id, UserId member, User actor) {
        Organization organization = get(id);
        organizations.findMembers(id).stream()
                .filter(user -> user.id().equals(member))
                .findFirst()
                .ifPresent(user -> {
                    organizations.removeMember(id, member);
                    publish(
                            actor,
                            organization,
                            OrganizationChanged.Kind.MEMBER_REMOVED,
                            List.of(new SettingChange("member", memberName(user), "")));
                });
    }

    private void publish(
            User actor, Organization organization, OrganizationChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new OrganizationChanged(actor, organization.name(), kind, changes));
    }

    private static String memberName(User user) {
        return user.displayName() + " <" + user.email().value() + ">";
    }

    private Organization get(OrganizationId id) {
        return organizations.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(OrganizationId id) {
        return new NotFoundException("no organization " + id.value());
    }
}
