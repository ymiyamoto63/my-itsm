package com.example.backend.analytics.monthlyreport.application;

import com.example.backend.analytics.monthlyreport.domain.MonthlyReportLetter;
import com.example.backend.analytics.monthlyreport.domain.ReportSchedule;
import com.example.backend.analytics.report.application.ContractReports;
import com.example.backend.analytics.report.domain.CustomerReport;
import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.integration.notification.application.Outbox;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.SiteLinks;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class MonthlyReportClock {

    private final MonthlyReports reports;
    private final Contracts contracts;
    private final ContractReports contractReports;
    private final Outbox outbox;
    private final SiteLinks site;
    private final TransactionTemplate transactions;
    private final Clock clock;

    MonthlyReportClock(
            MonthlyReports reports,
            Contracts contracts,
            ContractReports contractReports,
            Outbox outbox,
            SiteLinks site,
            TransactionTemplate transactions,
            Clock clock) {
        this.reports = reports;
        this.contracts = contracts;
        this.contractReports = contractReports;
        this.outbox = outbox;
        this.site = site;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.monthly-report.schedule}", zone = "Asia/Tokyo")
    public void tick() {
        LocalDate today =
                LocalDate.now(clock.withZone(BusinessCalendar.standard().zone()));
        for (ReportSchedule schedule : transactions.execute(status -> reports.schedules())) {
            schedule.dueOn(today)
                    .ifPresent(month -> transactions.executeWithoutResult(status -> send(schedule, month)));
        }
    }

    private void send(ReportSchedule schedule, YearMonth month) {
        ReportPeriod period = new ReportPeriod(month.atDay(1), month.atEndOfMonth());
        URI link = site.link("my-report?month=" + month);
        for (User recipient : reports.recipients(schedule.company())) {
            CustomerReport report = contractReports.reportOf(contracts.findApplyingTo(recipient.id()), period);
            if (!report.contracts().isEmpty()) {
                MonthlyReportLetter letter = MonthlyReportLetter.of(schedule.companyName(), month, report, link);
                outbox.send(new Mail(recipient.email(), null, letter.subject(), letter.body()));
            }
        }
        reports.markSent(schedule.company(), month);
    }
}
