package com.example.backend.analytics.monthlyreport.application;

import com.example.backend.analytics.monthlyreport.domain.MonthlyReport;
import com.example.backend.analytics.monthlyreport.domain.MonthlyReportChanged;
import com.example.backend.analytics.monthlyreport.domain.SendDay;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class MonthlyReportAdministration {

    public static final int MAX_RECIPIENTS = 20;

    private final MonthlyReports reports;
    private final CustomerCompanies companies;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public MonthlyReportAdministration(
            MonthlyReports reports, CustomerCompanies companies, ApplicationEventPublisher events, Clock clock) {
        this.reports = reports;
        this.companies = companies;
        this.events = events;
        this.clock = clock;
    }

    public record Setting(Optional<MonthlyReport> report, List<Participant> candidates) {}

    @Transactional(readOnly = true)
    public Setting get(CustomerCompanyId id) {
        var _ = company(id);
        return new Setting(reports.find(id), reports.candidates(id));
    }

    @Transactional
    public MonthlyReport set(CustomerCompanyId id, SendDay sendDay, Set<UserId> recipients, User actor) {
        CustomerCompany company = company(id);
        if (recipients.isEmpty() || recipients.size() > MAX_RECIPIENTS) {
            throw new InvalidInputException("a monthly report goes to 1 to " + MAX_RECIPIENTS + " recipients");
        }
        Set<UserId> candidates =
                reports.candidates(id).stream().map(Participant::id).collect(Collectors.toSet());
        if (!candidates.containsAll(recipients)) {
            throw new InvalidInputException("a monthly report goes only to active customers of the company");
        }
        Optional<MonthlyReport> before = reports.find(id);
        LocalDate today =
                LocalDate.now(clock.withZone(BusinessCalendar.standard().zone()));
        reports.save(id, sendDay, recipients, sendDay.lastMonthDueOn(today));
        MonthlyReport after = reports.find(id).orElseThrow();
        publish(actor, company, before, after.sendDay().value() + "", names(Optional.of(after)));
        return after;
    }

    @Transactional
    public void stop(CustomerCompanyId id, User actor) {
        CustomerCompany company = company(id);
        Optional<MonthlyReport> before = reports.find(id);
        if (before.isEmpty()) {
            return;
        }
        reports.stop(id);
        publish(actor, company, before, "", "");
    }

    private void publish(
            User actor, CustomerCompany company, Optional<MonthlyReport> before, String day, String recipients) {
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange(
                        "sendDay",
                        before.map(report -> report.sendDay().value() + "").orElse(""),
                        day),
                new SettingChange("reportRecipients", names(before), recipients));
        if (!changes.isEmpty()) {
            events.publishEvent(new MonthlyReportChanged(actor, company.name(), changes));
        }
    }

    private static String names(Optional<MonthlyReport> report) {
        return report.map(found -> found.recipients().stream()
                        .map(Participant::displayName)
                        .collect(Collectors.joining(", ")))
                .orElse("");
    }

    private CustomerCompany company(CustomerCompanyId id) {
        return companies.findById(id).orElseThrow(() -> new NotFoundException("no customer company " + id.value()));
    }
}
