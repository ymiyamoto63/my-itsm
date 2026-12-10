package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.organization.domain.OrganizationName;
import java.util.List;
import java.util.Optional;

public interface Organizations {

    List<Organization> findAll();

    Optional<Organization> findById(OrganizationId id);

    List<Organization> findByMember(UserId member);

    Memberships membershipsOf(UserId member);

    Memberships spanOf(CustomerScopeId scope);

    Organization insert(OrganizationName name, CustomerCompanyId company);

    void moveTo(OrganizationId id, CustomerCompanyId company);

    void rename(OrganizationId id, OrganizationName name);

    void delete(OrganizationId id);

    List<User> findMembers(OrganizationId id);

    void addMember(OrganizationId id, UserId member);

    void removeMember(OrganizationId id, UserId member);
}
