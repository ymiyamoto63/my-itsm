package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.SharingTarget;
import com.example.backend.platform.supportdesk.domain.CustomerReach;
import com.example.backend.platform.supportdesk.domain.PortalAccess;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class SupportDeskReach {

    private final SupportDesks supportDesks;
    private final PortalAudiences audiences;
    private final AgentScope scope;
    private final Organizations organizations;
    private final CustomerCompanies companies;
    private final SupportDeskAdministration administration;
    private final SupportDeskHandlers handlers;

    public SupportDeskReach(
            SupportDesks supportDesks,
            PortalAudiences audiences,
            AgentScope scope,
            Organizations organizations,
            CustomerCompanies companies,
            SupportDeskAdministration administration,
            SupportDeskHandlers handlers) {
        this.supportDesks = supportDesks;
        this.audiences = audiences;
        this.scope = scope;
        this.organizations = organizations;
        this.companies = companies;
        this.administration = administration;
        this.handlers = handlers;
    }

    @Transactional(readOnly = true)
    public List<SharingTarget> sharableBy(User viewer, SupportDeskKey key) {
        SupportDesk supportDesk = administration.getSupportDeskFor(viewer, key);
        List<SharingTarget> targets = new ArrayList<>();
        organizations.findByMember(viewer.id()).stream()
                .filter(organization -> audiences.admitsOrganization(supportDesk.id(), organization.id()))
                .map(SharingTarget::of)
                .forEach(targets::add);
        companies.findByMember(viewer.id()).stream()
                .filter(company -> company.organizations().size() > 1)
                .filter(company -> audiences.admitsCompany(supportDesk.id(), company.id()))
                .map(SharingTarget::of)
                .forEach(targets::add);
        return targets;
    }

    @Transactional(readOnly = true)
    public Optional<SharingTarget> sharable(User viewer, SupportDeskKey key, UUID target) {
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

    @Transactional(readOnly = true)
    public boolean admits(User user, SupportDeskKey key) {
        return user.role().isStaff() ? scope.handles(user, key) : admitsCustomer(user, key);
    }

    @Transactional(readOnly = true)
    public boolean mayApprove(User user, SupportDeskKey key) {
        return user.role().isStaff() ? handlers.approvesFor(user.id(), key) : admitsCustomer(user, key);
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public boolean admitsMailFrom(@Nullable User sender, SupportDesk supportDesk, RequestTypeId type) {
        if (sender == null) {
            return audiences.find(supportDesk.id()) == PortalAccess.EVERYONE;
        }
        return sender.role().isStaff()
                ? scope.handlesMailFrom(sender, supportDesk.key())
                : admitsCustomer(sender, supportDesk.key())
                        && !audiences
                                .withheldFrom(sender.id(), supportDesk.id())
                                .contains(type);
    }

    private boolean admitsCustomer(User customer, SupportDeskKey key) {
        return supportDesks
                .findByKey(key)
                .filter(supportDesk -> audiences.admitting(customer.id()).contains(supportDesk.id()))
                .isPresent();
    }
}
