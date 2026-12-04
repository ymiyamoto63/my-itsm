package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.project.domain.CustomerReach;
import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.RequestTypeId;
import java.util.Set;

public interface PortalAudiences {

    PortalAccess find(ProjectId project);

    void save(ProjectId project, PortalAccess access);

    Set<ProjectId> admitting(UserId customer);

    boolean admitsOrganization(ProjectId project, OrganizationId organization);

    boolean admitsCompany(ProjectId project, CustomerCompanyId company);

    CustomerReach reachOf(UserId agent);

    Set<RequestTypeId> withheldFrom(UserId customer, ProjectId project);
}
