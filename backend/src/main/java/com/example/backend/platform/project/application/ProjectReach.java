package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.project.domain.CustomerReach;
import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.PortalAudience;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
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
    private final ProjectAdministration administration;

    public ProjectReach(
            ServiceProjects projects,
            PortalAudiences audiences,
            AgentScope scope,
            Organizations organizations,
            ProjectAdministration administration) {
        this.projects = projects;
        this.audiences = audiences;
        this.scope = scope;
        this.organizations = organizations;
        this.administration = administration;
    }

    @Transactional(readOnly = true)
    public List<Organization> sharableBy(User viewer, ProjectKey key) {
        PortalAudience audience =
                audiences.find(administration.getProjectFor(viewer, key).id());
        return organizations.findByMember(viewer.id()).stream()
                .filter(organization -> audience.admitsOrganization(organization.id()))
                .toList();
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

    @Transactional(readOnly = true)
    public boolean admitsOrganization(OrganizationId organization, ProjectKey key) {
        return projects.findByKey(key)
                .map(project -> audiences.find(project.id()).admitsOrganization(organization))
                .orElse(false);
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public boolean admitsMailFrom(@Nullable User sender, ServiceProject project) {
        if (sender == null) {
            return audiences.find(project.id()).access() == PortalAccess.EVERYONE;
        }
        return sender.role().isStaff()
                ? scope.handlesMailFrom(sender, project.key())
                : admitsCustomer(sender, project.key());
    }

    private boolean admitsCustomer(User customer, ProjectKey key) {
        return projects.findByKey(key)
                .filter(project -> audiences.admitting(customer.id()).contains(project.id()))
                .isPresent();
    }
}
