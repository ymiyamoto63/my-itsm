package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerCompanyName;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationChanged;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.organization.domain.OrganizationName;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class OrganizationAdministration {

    private final Organizations organizations;
    private final CustomerCompanies companies;
    private final CustomerCompanyAdministration companyAdministration;
    private final Users users;
    private final ApplicationEventPublisher events;

    public OrganizationAdministration(
            Organizations organizations,
            CustomerCompanies companies,
            CustomerCompanyAdministration companyAdministration,
            Users users,
            ApplicationEventPublisher events) {
        this.organizations = organizations;
        this.companies = companies;
        this.companyAdministration = companyAdministration;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public Organization create(OrganizationName name, @Nullable CustomerCompanyId company, User actor) {
        CustomerCompany owner = company == null
                ? companyAdministration.create(new CustomerCompanyName(name.value()), actor)
                : chosen(company);
        Organization created = organizations.insert(name, owner.id());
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
    public Organization move(OrganizationId id, CustomerCompanyId company, User actor) {
        Organization organization = get(id);
        CustomerCompany before = companies.findByOrganization(id);
        CustomerCompany after = chosen(company);
        if (!before.id().equals(after.id())) {
            organizations.moveTo(id, after.id());
            publish(
                    actor,
                    organization,
                    OrganizationChanged.Kind.MOVED,
                    List.of(new SettingChange("company", before.name(), after.name())));
        }
        return organization;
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

    @CanIgnoreReturnValue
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
                    List.of(new SettingChange("member", "", user.nameWithEmail())));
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
                            List.of(new SettingChange("member", user.nameWithEmail(), "")));
                });
    }

    private void publish(
            User actor, Organization organization, OrganizationChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new OrganizationChanged(actor, organization.name(), kind, changes));
    }

    private CustomerCompany chosen(CustomerCompanyId company) {
        return companies
                .findById(company)
                .orElseThrow(() -> new InvalidInputException("no customer company " + company.value()));
    }

    private Organization get(OrganizationId id) {
        return organizations.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(OrganizationId id) {
        return new NotFoundException("no organization " + id.value());
    }
}
