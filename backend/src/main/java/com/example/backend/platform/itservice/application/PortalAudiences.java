package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface PortalAudiences {

    Set<ItServiceId> admitting(UserId customer);

    Map<ItServiceId, Optional<LocalDate>> contractedUntil(UserId customer);

    Set<UserId> customersOf(ItServiceId itService);

    boolean admitsOrganization(ItServiceId itService, OrganizationId organization);

    boolean admitsCompany(ItServiceId itService, CustomerCompanyId company);

    CustomerReach reachOf(Set<ItServiceId> handled);

    Set<RequestTypeId> withheldFrom(UserId customer, ItServiceId itService);
}
