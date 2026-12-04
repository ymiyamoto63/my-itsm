package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.project.domain.PortalAudience;
import com.example.backend.platform.project.domain.PortalAudienceMembers;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class PortalAudienceAdministration {

    private final ProjectAdministration projects;
    private final PortalAudiences audiences;
    private final Users users;
    private final Organizations organizations;
    private final ApplicationEventPublisher events;

    public PortalAudienceAdministration(
            ProjectAdministration projects,
            PortalAudiences audiences,
            Users users,
            Organizations organizations,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.audiences = audiences;
        this.users = users;
        this.organizations = organizations;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PortalAudienceMembers get(ProjectKey key) {
        return members(audiences.find(projects.getProject(key).id()));
    }

    @Transactional
    public PortalAudienceMembers update(ProjectKey key, PortalAudience audience, User actor) {
        ServiceProject project = projects.getProject(key);
        PortalAudienceMembers before = members(audiences.find(project.id()));
        PortalAudienceMembers after = members(audience);
        audiences.save(project.id(), audience);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange(
                        "portalAccess", before.access().name(), after.access().name()),
                new SettingChange("portalCustomers", customerNames(before), customerNames(after)),
                new SettingChange("portalOrganizations", organizationNames(before), organizationNames(after)));
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectSettingChanged(actor, key, ProjectSetting.PORTAL_ACCESS, null, changes));
        }
        return after;
    }

    private PortalAudienceMembers members(PortalAudience audience) {
        List<User> customers = audience.customers().stream()
                .map(this::customer)
                .sorted(Comparator.comparing(User::displayName))
                .toList();
        List<Organization> listed = audience.organizations().stream()
                .map(this::organization)
                .sorted(Comparator.comparing(Organization::name))
                .toList();
        return new PortalAudienceMembers(audience.access(), customers, listed);
    }

    private User customer(UserId id) {
        return users.findById(id)
                .filter(user -> user.role() == Role.CUSTOMER)
                .orElseThrow(() -> new InvalidInputException(id.value() + " must be a customer"));
    }

    private Organization organization(OrganizationId id) {
        return organizations
                .findById(id)
                .orElseThrow(() -> new InvalidInputException(id.value() + " must be an organization"));
    }

    private static String customerNames(PortalAudienceMembers members) {
        return members.customers().stream().map(User::displayName).collect(Collectors.joining("、"));
    }

    private static String organizationNames(PortalAudienceMembers members) {
        return members.organizations().stream().map(Organization::name).collect(Collectors.joining("、"));
    }
}
