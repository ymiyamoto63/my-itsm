package com.example.backend.analytics.monthlyreport.application;

import com.example.backend.analytics.monthlyreport.domain.MonthlyReport;
import com.example.backend.analytics.monthlyreport.domain.ReportSchedule;
import com.example.backend.analytics.monthlyreport.domain.SendDay;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MonthlyReports {

    Optional<MonthlyReport> find(CustomerCompanyId company);

    List<Participant> candidates(CustomerCompanyId company);

    void save(CustomerCompanyId company, SendDay sendDay, Set<UserId> recipients, YearMonth firstSentThrough);

    void stop(CustomerCompanyId company);

    List<ReportSchedule> schedules();

    List<User> recipients(CustomerCompanyId company);

    void markSent(CustomerCompanyId company, YearMonth month);
}
