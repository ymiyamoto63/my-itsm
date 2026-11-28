package com.example.backend.organization.application;

import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.organization.domain.Organization;
import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.organization.domain.OrganizationName;
import java.util.List;
import java.util.Optional;

public interface Organizations {

    List<Organization> findAll();

    Optional<Organization> findById(OrganizationId id);

    List<Organization> findByMember(UserId member);

    Organization insert(OrganizationName name);

    boolean rename(OrganizationId id, OrganizationName name);

    boolean delete(OrganizationId id);

    List<User> findMembers(OrganizationId id);

    void addMember(OrganizationId id, UserId member);

    void removeMember(OrganizationId id, UserId member);
}
