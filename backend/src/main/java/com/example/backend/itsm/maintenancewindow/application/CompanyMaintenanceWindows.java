package com.example.backend.itsm.maintenancewindow.application;

import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindows;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.util.Collection;
import java.util.Map;

public interface CompanyMaintenanceWindows {

    MaintenanceWindows find(CustomerCompanyId company);

    Map<CustomerCompanyId, MaintenanceWindows> findAll(Collection<CustomerCompanyId> companies);

    void replace(CustomerCompanyId company, MaintenanceWindows windows);
}
