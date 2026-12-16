package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ItServiceReach {

    private final ItServices itServices;
    private final PortalAudiences audiences;
    private final AgentScope scope;
    private final Organizations organizations;
    private final CustomerCompanies companies;
    private final ItServiceAdministration administration;
    private final ItServiceHandlers handlers;

    public ItServiceReach(
            ItServices itServices,
            PortalAudiences audiences,
            AgentScope scope,
            Organizations organizations,
            CustomerCompanies companies,
            ItServiceAdministration administration,
            ItServiceHandlers handlers) {
        this.itServices = itServices;
        this.audiences = audiences;
        this.scope = scope;
        this.organizations = organizations;
        this.companies = companies;
        this.administration = administration;
        this.handlers = handlers;
    }

    @Transactional(readOnly = true)
    public List<CustomerScope> sharableBy(User viewer, ItServiceKey key) {
        ItService itService = administration.getItServiceFor(viewer, key);
        List<CustomerScope> targets = new ArrayList<>();
        organizations.findByMember(viewer.id()).stream()
                .filter(organization -> audiences.admitsOrganization(itService.id(), organization.id()))
                .map(CustomerScope::of)
                .forEach(targets::add);
        companies.findByMember(viewer.id()).stream()
                .filter(company -> company.organizations().size() > 1)
                .filter(company -> audiences.admitsCompany(itService.id(), company.id()))
                .map(CustomerScope::of)
                .forEach(targets::add);
        return targets;
    }

    @Transactional(readOnly = true)
    public Optional<CustomerScope> sharable(User viewer, ItServiceKey key, UUID target) {
        return sharableBy(viewer, key).stream()
                .filter(candidate -> candidate.id().equals(target))
                .findFirst();
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public CustomerReach customersOf(User staff) {
        return staff.role() == Role.AGENT ? audiences.reachOf(handlers.handledBy(staff.id())) : CustomerReach.EVERYONE;
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public List<Organization> organizationsOf(User staff) {
        CustomerReach reach = customersOf(staff);
        return organizations.findAll().stream()
                .filter(organization -> reach.reachesOrganization(organization.id()))
                .toList();
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public List<CustomerScope> customerScopesOf(User staff) {
        CustomerReach reach = customersOf(staff);
        List<CustomerScope> scopes = new ArrayList<>();
        for (CustomerCompany company : companies.findAll()) {
            List<Organization> served = company.organizations().stream()
                    .filter(organization -> reach.reachesOrganization(organization.id()))
                    .toList();
            if (reach.everyone() || !served.isEmpty()) {
                scopes.add(CustomerScope.of(company));
            }
            served.stream().map(CustomerScope::of).forEach(scopes::add);
        }
        return scopes;
    }

    @Transactional(readOnly = true)
    public boolean admits(User user, ItServiceKey key) {
        return user.role().isStaff() ? scope.handles(user, key) : admitsCustomer(user, key);
    }

    @Transactional(readOnly = true)
    public boolean mayApprove(User user, ItServiceKey key) {
        return user.role().isStaff() ? handlers.approvesFor(user.id(), key) : admitsCustomer(user, key);
    }

    @Transactional(readOnly = true)
    public Set<UserId> approversAmong(ItServiceKey key, Set<UserId> candidates) {
        if (candidates.isEmpty()) {
            return Set.of();
        }
        Set<UserId> approvers = new HashSet<>(handlers.approversOf(key));
        approvers.retainAll(candidates);
        itServices
                .findByKey(key)
                .ifPresent(itService -> approvers.addAll(audiences.admittedAmong(itService.id(), candidates)));
        return Set.copyOf(approvers);
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public boolean servesByMail(User customer, ItServiceKey key) {
        return !customer.role().isStaff() && admitsCustomer(customer, key);
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public boolean admitsMailFrom(User sender, ItService itService, RequestTypeId type) {
        return sender.role().isStaff()
                ? scope.handlesMailFrom(sender, itService.key())
                : admitsCustomer(sender, itService.key())
                        && !audiences.withheldFrom(sender.id(), itService.id()).contains(type);
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public boolean admitsRequestFrom(User reporter, ItService itService, RequestTypeId type) {
        return reporter.role().isStaff()
                || (admitsCustomer(reporter, itService.key())
                        && !audiences
                                .withheldFrom(reporter.id(), itService.id())
                                .contains(type));
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public boolean admitsSharing(ItService itService, CustomerScope target) {
        return switch (target.kind()) {
            case ORGANIZATION -> audiences.admitsOrganization(itService.id(), new OrganizationId(target.id()));
            case COMPANY -> audiences.admitsCompany(itService.id(), new CustomerCompanyId(target.id()));
        };
    }

    private boolean admitsCustomer(User customer, ItServiceKey key) {
        return itServices
                .findByKey(key)
                .filter(itService -> audiences.admitting(customer.id()).contains(itService.id()))
                .isPresent();
    }
}
