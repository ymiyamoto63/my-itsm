package com.example.backend.organization.application;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.organization.domain.Organization;
import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.organization.domain.OrganizationName;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class OrganizationAdministration {

    private final Organizations organizations;
    private final Users users;

    public OrganizationAdministration(Organizations organizations, Users users) {
        this.organizations = organizations;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<Organization> list() {
        return organizations.findAll();
    }

    @Transactional
    public Organization create(OrganizationName name) {
        return organizations.insert(name);
    }

    @Transactional
    public Organization rename(OrganizationId id, OrganizationName name) {
        if (!organizations.rename(id, name)) {
            throw notFound(id);
        }
        return new Organization(id, name.value());
    }

    @Transactional
    public void delete(OrganizationId id) {
        if (!organizations.delete(id)) {
            throw notFound(id);
        }
    }

    @Transactional(readOnly = true)
    public List<User> members(OrganizationId id) {
        return organizations.findMembers(get(id).id());
    }

    @Transactional
    public User addMember(OrganizationId id, EmailAddress email) {
        Organization organization = get(id);
        User user = users.findAccountByEmail(email)
                .map(UserAccount::user)
                .orElseThrow(() -> new NotFoundException("no user " + email.value()));
        if (user.role() != Role.CUSTOMER) {
            throw new InvalidInputException("only customers can belong to an organization");
        }
        organizations.addMember(organization.id(), user.id());
        return user;
    }

    @Transactional
    public void removeMember(OrganizationId id, UserId member) {
        organizations.removeMember(get(id).id(), member);
    }

    private Organization get(OrganizationId id) {
        return organizations.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(OrganizationId id) {
        return new NotFoundException("no organization " + id.value());
    }
}
