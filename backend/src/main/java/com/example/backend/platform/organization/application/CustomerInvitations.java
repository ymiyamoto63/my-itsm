package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.application.AccountInvitations;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.InvitableOrganization;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CustomerInvitations {

    private final Organizations organizations;
    private final CustomerCompanies companies;
    private final ServedOrganizations served;
    private final OrganizationMembership membership;
    private final Users users;
    private final AccountInvitations invitations;

    public CustomerInvitations(
            Organizations organizations,
            CustomerCompanies companies,
            ServedOrganizations served,
            OrganizationMembership membership,
            Users users,
            AccountInvitations invitations) {
        this.organizations = organizations;
        this.companies = companies;
        this.served = served;
        this.membership = membership;
        this.users = users;
        this.invitations = invitations;
    }

    @Transactional(readOnly = true)
    public List<InvitableOrganization> invitable(User actor) {
        Map<OrganizationId, String> companyNames = new HashMap<>();
        for (CustomerCompany company : companies.findAll()) {
            company.organizations().forEach(organization -> companyNames.put(organization.id(), company.name()));
        }
        Predicate<OrganizationId> reachable = reachableBy(actor);
        return organizations.findAll().stream()
                .filter(organization -> reachable.test(organization.id()))
                .map(organization -> new InvitableOrganization(organization, companyNames.get(organization.id())))
                .sorted(Comparator.comparing(
                        invitable -> invitable.organization().name()))
                .toList();
    }

    @Transactional
    public boolean invite(User actor, OrganizationId id, EmailAddress email, String displayName) {
        Organization organization = organizations
                .findById(id)
                .filter(found -> reachableBy(actor).test(found.id()))
                .orElseThrow(() -> new NotFoundException("no organization " + id.value()));
        Optional<User> existing = users.findAccountByEmail(email).map(UserAccount::user);
        if (existing.isPresent() && actor.role() != Role.ADMIN) {
            requireSameCompany(id, existing.get());
        }
        User customer = existing.orElseGet(() -> invitations
                .invite(email, displayName, Role.CUSTOMER, actor)
                .account()
                .user());
        membership.add(organization, customer, actor);
        return existing.isEmpty();
    }

    private void requireSameCompany(OrganizationId target, User customer) {
        Map<OrganizationId, CustomerCompanyId> companyOf = new HashMap<>();
        for (CustomerCompany company : companies.findAll()) {
            company.organizations().forEach(organization -> companyOf.put(organization.id(), company.id()));
        }
        CustomerCompanyId company = companyOf.get(target);
        boolean elsewhere = organizations.findByMember(customer.id()).stream()
                .anyMatch(organization -> !Objects.equals(companyOf.get(organization.id()), company));
        if (elsewhere) {
            throw new InvalidInputException("the customer belongs to another company");
        }
    }

    private Predicate<OrganizationId> reachableBy(User actor) {
        if (actor.role() == Role.ADMIN) {
            return organization -> true;
        }
        return served.servedBy(actor)::contains;
    }
}
