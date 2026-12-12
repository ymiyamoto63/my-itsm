package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationChanged;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
class OrganizationMembership {

    private final Organizations organizations;
    private final ApplicationEventPublisher events;

    OrganizationMembership(Organizations organizations, ApplicationEventPublisher events) {
        this.organizations = organizations;
        this.events = events;
    }

    void add(Organization organization, User user, User actor) {
        if (user.role() != Role.CUSTOMER) {
            throw new InvalidInputException("only customers can belong to an organization");
        }
        if (!organizations.findMembers(organization.id()).contains(user)) {
            organizations.addMember(organization.id(), user.id());
            events.publishEvent(new OrganizationChanged(
                    actor,
                    organization.name(),
                    OrganizationChanged.Kind.MEMBER_ADDED,
                    List.of(new SettingChange("member", "", user.nameWithEmail()))));
        }
    }
}
