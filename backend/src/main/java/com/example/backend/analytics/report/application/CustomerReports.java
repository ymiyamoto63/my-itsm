package com.example.backend.analytics.report.application;

import com.example.backend.analytics.report.domain.Availability;
import com.example.backend.analytics.report.domain.ContractReport;
import com.example.backend.analytics.report.domain.CustomerReport;
import com.example.backend.analytics.report.domain.Outage;
import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractPeriod;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.selfservice.announcement.application.Announcements;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.satisfaction.application.Satisfactions;
import com.example.backend.servicedesk.sla.application.SlaMeter;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CustomerReports {

    private final ItServiceReach reach;
    private final ItServiceHandlers handlers;
    private final ItServices itServices;
    private final BusinessCalendars calendars;
    private final Contracts contracts;
    private final ServiceRequests requests;
    private final RequestActivities activities;
    private final SlaMeter meter;
    private final Satisfactions satisfactions;
    private final Announcements announcements;
    private final Organizations organizations;
    private final Clock clock;

    public CustomerReports(
            ItServiceReach reach,
            ItServiceHandlers handlers,
            ItServices itServices,
            BusinessCalendars calendars,
            Contracts contracts,
            ServiceRequests requests,
            RequestActivities activities,
            SlaMeter meter,
            Satisfactions satisfactions,
            Announcements announcements,
            Organizations organizations,
            Clock clock) {
        this.reach = reach;
        this.handlers = handlers;
        this.itServices = itServices;
        this.calendars = calendars;
        this.contracts = contracts;
        this.requests = requests;
        this.activities = activities;
        this.meter = meter;
        this.satisfactions = satisfactions;
        this.announcements = announcements;
        this.organizations = organizations;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CustomerReport report(CustomerCompanyId company, ReportPeriod period, User viewer) {
        CustomerScopeId scope = new CustomerScopeId(CustomerScope.Kind.COMPANY, company.value());
        if (reach.customerScopesOf(viewer).stream()
                .noneMatch(found -> found.ref().equals(scope))) {
            throw new NotFoundException("no customer company " + company.value());
        }
        Predicate<ItServiceId> shown = shownTo(viewer);
        return reportOf(
                contracts.findByCompany(company).stream()
                        .filter(contract -> shown.test(contract.service()))
                        .toList(),
                period);
    }

    @SignedIn
    @Transactional(readOnly = true)
    public CustomerReport mine(ReportPeriod period, User viewer) {
        return reportOf(contracts.findApplyingTo(viewer.id()), period);
    }

    private CustomerReport reportOf(List<Contract> found, ReportPeriod period) {
        Map<ItServiceId, ItService> services =
                itServices.findAll().stream().collect(Collectors.toMap(ItService::id, Function.identity()));
        return new CustomerReport(
                period,
                found.stream()
                        .filter(contract -> contract.period().overlaps(period.first(), period.last()))
                        .map(contract ->
                                reportOf(contract, Objects.requireNonNull(services.get(contract.service())), period))
                        .toList());
    }

    private Predicate<ItServiceId> shownTo(User viewer) {
        if (viewer.role() != Role.AGENT) {
            return service -> true;
        }
        return handlers.handledBy(viewer.id())::contains;
    }

    private ContractReport reportOf(Contract contract, ItService itService, ReportPeriod period) {
        ZoneId zone = calendars.find(itService.id()).zone();
        List<ServiceRequest> created =
                requests.findCreatedUnderContract(contract.id(), period.start(zone), period.end(zone));
        List<RequestId> ids = created.stream().map(ServiceRequest::id).toList();
        return ContractReport.of(
                contract,
                created,
                meter.readings(itService.key(), created, activities.findByRequests(ids)),
                satisfactions.findByRequests(ids),
                availabilityOf(contract, period, zone).orElse(null));
    }

    private Optional<Availability> availabilityOf(Contract contract, ReportPeriod period, ZoneId zone) {
        ContractPeriod term = contract.period();
        Instant from = Collections.max(
                List.of(period.start(zone), term.startsOn().atStartOfDay(zone).toInstant()));
        List<Instant> ends = new ArrayList<>(List.of(period.end(zone), clock.instant()));
        LocalDate endsOn = term.endsOn();
        if (endsOn != null) {
            ends.add(endsOn.plusDays(1).atStartOfDay(zone).toInstant());
        }
        Instant to = Collections.min(ends);
        Memberships span = organizations.spanOf(contract.party().ref());
        List<Outage> outages = announcements.findOutages(contract.service(), from, to).stream()
                .filter(announcement -> announcement.isFor(span))
                .map(announcement -> new Outage(
                        announcement.draft().startsAt(),
                        Objects.requireNonNullElse(announcement.draft().endsAt(), to)))
                .toList();
        return Availability.measure(from, to, outages, contract.plan().availabilityTarget());
    }
}
