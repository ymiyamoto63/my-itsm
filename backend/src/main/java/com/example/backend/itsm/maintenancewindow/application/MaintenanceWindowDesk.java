package com.example.backend.itsm.maintenancewindow.application;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.itsm.affectedservice.application.AffectedServices;
import com.example.backend.itsm.change.application.ChangeRecords;
import com.example.backend.itsm.change.domain.ChangePlan;
import com.example.backend.itsm.change.domain.ChangeRecord;
import com.example.backend.itsm.maintenancewindow.domain.AffectedCompany;
import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindows;
import com.example.backend.itsm.maintenancewindow.domain.MaintenanceWindowsChanged;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class MaintenanceWindowDesk {

    private final CompanyMaintenanceWindows windows;
    private final CustomerCompanies companies;
    private final RequestChanges changes;
    private final ChangeRecords records;
    private final AffectedServices affectedServices;
    private final Contracts contracts;
    private final ItServiceReach reach;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public MaintenanceWindowDesk(
            CompanyMaintenanceWindows windows,
            CustomerCompanies companies,
            RequestChanges changes,
            ChangeRecords records,
            AffectedServices affectedServices,
            Contracts contracts,
            ItServiceReach reach,
            ApplicationEventPublisher events,
            Clock clock) {
        this.windows = windows;
        this.companies = companies;
        this.changes = changes;
        this.records = records;
        this.affectedServices = affectedServices;
        this.contracts = contracts;
        this.reach = reach;
        this.events = events;
        this.clock = clock;
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public MaintenanceWindows of(CustomerCompanyId id) {
        var _ = company(id);
        return windows.find(id);
    }

    @AdminOnly
    @Transactional
    public MaintenanceWindows replace(CustomerCompanyId id, MaintenanceWindows replacement, User actor) {
        CustomerCompany company = company(id);
        MaintenanceWindows before = windows.find(id);
        windows.replace(id, replacement);
        if (!before.text().equals(replacement.text())) {
            events.publishEvent(new MaintenanceWindowsChanged(
                    actor, company.name(), new SettingChange("maintenanceWindows", before.text(), replacement.text())));
        }
        return windows.find(id);
    }

    @Transactional(readOnly = true)
    public List<AffectedCompany> affectedBy(RequestKey key, User viewer) {
        ChangePlan plan =
                records.find(changes.get(key).id()).map(ChangeRecord::plan).orElse(null);
        ZoneId zone = BusinessCalendar.standard().zone();
        LocalDate first = plan == null
                ? LocalDate.now(clock.withZone(zone))
                : plan.start().atZone(zone).toLocalDate();
        LocalDate last = plan == null ? first : plan.end().atZone(zone).toLocalDate();
        Set<CustomerScopeId> reachable =
                reach.customerScopesOf(viewer).stream().map(CustomerScope::ref).collect(Collectors.toSet());
        Map<CustomerCompanyId, String> affected = new LinkedHashMap<>();
        for (CatalogEntry service : affectedServices.servicesOf(key)) {
            for (Contract contract : contracts.findByService(service.id())) {
                if (contract.period().overlaps(first, last)) {
                    CustomerCompany company = companyOf(contract.party());
                    if (reachable.contains(new CustomerScopeId(
                            CustomerScope.Kind.COMPANY, company.id().value()))) {
                        affected.put(company.id(), company.name());
                    }
                }
            }
        }
        Map<CustomerCompanyId, MaintenanceWindows> found = windows.findAll(affected.keySet());
        List<AffectedCompany> constrained = new ArrayList<>();
        affected.forEach((company, name) -> {
            MaintenanceWindows companyWindows = found.get(company);
            if (companyWindows != null) {
                constrained.add(new AffectedCompany(company, name, companyWindows, fits(companyWindows, plan, zone)));
            }
        });
        constrained.sort(Comparator.comparing(AffectedCompany::name));
        return constrained;
    }

    private static @Nullable Boolean fits(MaintenanceWindows windows, @Nullable ChangePlan plan, ZoneId zone) {
        return plan == null
                ? null
                : windows.cover(plan.start().atZone(zone), plan.end().atZone(zone));
    }

    private CustomerCompany companyOf(CustomerScope party) {
        return party.kind() == CustomerScope.Kind.COMPANY
                ? company(new CustomerCompanyId(party.id()))
                : companies.findByOrganization(new OrganizationId(party.id()));
    }

    private CustomerCompany company(CustomerCompanyId id) {
        return companies.findById(id).orElseThrow(() -> new NotFoundException("no customer company " + id.value()));
    }
}
