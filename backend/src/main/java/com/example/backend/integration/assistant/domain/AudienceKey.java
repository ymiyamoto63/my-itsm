package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;

public record AudienceKey(String value) {

    public static final AudienceKey PUBLIC = new AudienceKey("PUBLIC");
    public static final AudienceKey CUSTOMERS = new AudienceKey("CUSTOMERS");

    public static AudienceKey department(DepartmentId department) {
        return new AudienceKey("DEPT:" + department.value());
    }

    public static AudienceKey service(ItServiceId itService) {
        return new AudienceKey("SERVICE:" + itService.value());
    }

    public static AudienceKey customer(ItServiceId itService, CustomerScopeId customer) {
        String kind = customer.kind() == CustomerScope.Kind.COMPANY ? "COMPANY" : "ORG";
        return new AudienceKey(service(itService).value() + "/" + kind + ":" + customer.id());
    }
}
