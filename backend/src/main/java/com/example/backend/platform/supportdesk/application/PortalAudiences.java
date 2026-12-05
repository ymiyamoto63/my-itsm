package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.supportdesk.domain.CustomerReach;
import com.example.backend.platform.supportdesk.domain.PortalAccess;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import java.util.Set;

public interface PortalAudiences {

    PortalAccess find(SupportDeskId supportDesk);

    void save(SupportDeskId supportDesk, PortalAccess access);

    Set<SupportDeskId> admitting(UserId customer);

    boolean admitsOrganization(SupportDeskId supportDesk, OrganizationId organization);

    boolean admitsCompany(SupportDeskId supportDesk, CustomerCompanyId company);

    CustomerReach reachOf(Set<SupportDeskId> handled);

    Set<RequestTypeId> withheldFrom(UserId customer, SupportDeskId supportDesk);
}
