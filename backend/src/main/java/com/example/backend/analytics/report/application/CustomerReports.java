package com.example.backend.analytics.report.application;

import com.example.backend.analytics.report.domain.CustomerReport;
import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CustomerReports {

    private final ItServiceReach reach;
    private final ItServiceHandlers handlers;
    private final Contracts contracts;
    private final ContractReports contractReports;

    public CustomerReports(
            ItServiceReach reach, ItServiceHandlers handlers, Contracts contracts, ContractReports contractReports) {
        this.reach = reach;
        this.handlers = handlers;
        this.contracts = contracts;
        this.contractReports = contractReports;
    }

    @Transactional(readOnly = true)
    public CustomerReport report(CustomerCompanyId company, ReportPeriod period, User viewer) {
        CustomerScopeId scope = new CustomerScopeId(CustomerScope.Kind.COMPANY, company.value());
        if (reach.customerScopesOf(viewer).stream()
                .noneMatch(found -> found.ref().equals(scope))) {
            throw new NotFoundException("no customer company " + company.value());
        }
        Predicate<ItServiceId> shown = shownTo(viewer);
        return contractReports.reportOf(
                contracts.findByCompany(company).stream()
                        .filter(contract -> shown.test(contract.service()))
                        .toList(),
                period);
    }

    @SignedIn
    @Transactional(readOnly = true)
    public CustomerReport mine(ReportPeriod period, User viewer) {
        return contractReports.reportOf(contracts.findApplyingTo(viewer.id()), period);
    }

    private Predicate<ItServiceId> shownTo(User viewer) {
        if (viewer.role() != Role.AGENT) {
            return service -> true;
        }
        return handlers.handledBy(viewer.id())::contains;
    }
}
