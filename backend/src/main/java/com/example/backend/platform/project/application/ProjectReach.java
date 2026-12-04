package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.SharingTarget;
import com.example.backend.platform.project.domain.CustomerReach;
import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.project.domain.ServiceProject;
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
public class ProjectReach {

    private final ServiceProjects projects;
    private final PortalAudiences audiences;
    private final AgentScope scope;
    private final Organizations organizations;
    private final CustomerCompanies companies;
    private final ProjectAdministration administration;

    public ProjectReach(
            ServiceProjects projects,
            PortalAudiences audiences,
            AgentScope scope,
            Organizations organizations,
            CustomerCompanies companies,
            ProjectAdministration administration) {
        this.projects = projects;
        this.audiences = audiences;
        this.scope = scope;
        this.organizations = organizations;
        this.companies = companies;
        this.administration = administration;
    }

    @Transactional(readOnly = true)
    public List<SharingTarget> sharableBy(User viewer, ProjectKey key) {
        ServiceProject project = administration.getProjectFor(viewer, key);
        List<SharingTarget> targets = new ArrayList<>();
        organizations.findByMember(viewer.id()).stream()
                .filter(organization -> audiences.admitsOrganization(project.id(), organization.id()))
                .map(SharingTarget::of)
                .forEach(targets::add);
        companies.findByMember(viewer.id()).stream()
                .filter(company -> company.organizations().size() > 1)
                .filter(company -> audiences.admitsCompany(project.id(), company.id()))
                .map(SharingTarget::of)
                .forEach(targets::add);
        return targets;
    }

    @Transactional(readOnly = true)
    public Optional<SharingTarget> sharable(User viewer, ProjectKey key, UUID target) {
        return sharableBy(viewer, key).stream()
                .filter(candidate -> candidate.id().equals(target))
                .findFirst();
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public CustomerReach customersOf(User staff) {
        return staff.role() == Role.AGENT ? audiences.reachOf(staff.id()) : CustomerReach.EVERYONE;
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
    public boolean admits(User user, ProjectKey key) {
        return user.role().isStaff() ? scope.handles(user, key) : admitsCustomer(user, key);
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public boolean admitsMailFrom(@Nullable User sender, ServiceProject project, RequestTypeId type) {
        if (sender == null) {
            return audiences.find(project.id()) == PortalAccess.EVERYONE;
        }
        return sender.role().isStaff()
                ? scope.handlesMailFrom(sender, project.key())
                : admitsCustomer(sender, project.key())
                        && !audiences.withheldFrom(sender.id(), project.id()).contains(type);
    }

    private boolean admitsCustomer(User customer, ProjectKey key) {
        return projects.findByKey(key)
                .filter(project -> audiences.admitting(customer.id()).contains(project.id()))
                .isPresent();
    }
}
