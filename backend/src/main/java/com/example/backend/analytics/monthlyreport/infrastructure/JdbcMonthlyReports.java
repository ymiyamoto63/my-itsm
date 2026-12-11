package com.example.backend.analytics.monthlyreport.infrastructure;

import com.example.backend.analytics.monthlyreport.application.MonthlyReports;
import com.example.backend.analytics.monthlyreport.domain.MonthlyReport;
import com.example.backend.analytics.monthlyreport.domain.ReportSchedule;
import com.example.backend.analytics.monthlyreport.domain.SendDay;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcMonthlyReports implements MonthlyReports {

    private static final String ACTIVE_CUSTOMERS_OF_THE_COMPANY = """
            u.role = 'CUSTOMER' AND u.deactivated_at IS NULL
            AND EXISTS (SELECT 1 FROM organization_members m JOIN organizations o ON o.id = m.organization_id
                        WHERE m.user_id = u.id AND o.company_id = :company)
            """;

    private final JdbcClient jdbc;

    JdbcMonthlyReports(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<MonthlyReport> find(CustomerCompanyId company) {
        return jdbc.sql("SELECT send_day FROM monthly_reports WHERE company_id = :company")
                .param("company", company.value())
                .query(Integer.class)
                .optional()
                .map(day -> new MonthlyReport(
                        company,
                        new SendDay(day),
                        jdbc.sql("""
                                        SELECT u.id, u.display_name FROM monthly_report_recipients r
                                        JOIN users u ON u.id = r.user_id
                                        WHERE r.company_id = :company AND\s""" + ACTIVE_CUSTOMERS_OF_THE_COMPANY + " ORDER BY u.display_name, u.id")
                                .param("company", company.value())
                                .query(JdbcMonthlyReports::participant)
                                .list()));
    }

    @Override
    public List<Participant> candidates(CustomerCompanyId company) {
        return jdbc.sql("SELECT u.id, u.display_name FROM users u WHERE " + ACTIVE_CUSTOMERS_OF_THE_COMPANY
                        + " ORDER BY u.display_name, u.id")
                .param("company", company.value())
                .query(JdbcMonthlyReports::participant)
                .list();
    }

    @Override
    public void save(CustomerCompanyId company, SendDay sendDay, Set<UserId> recipients, YearMonth firstSentThrough) {
        jdbc.sql("""
                        INSERT INTO monthly_reports (company_id, send_day, sent_through)
                        VALUES (:company, :day, :sentThrough)
                        ON CONFLICT (company_id) DO UPDATE SET send_day = EXCLUDED.send_day
                        """)
                .param("company", company.value())
                .param("day", sendDay.value())
                .param("sentThrough", firstSentThrough.atDay(1))
                .update();
        jdbc.sql("DELETE FROM monthly_report_recipients WHERE company_id = :company")
                .param("company", company.value())
                .update();
        jdbc.sql("""
                        INSERT INTO monthly_report_recipients (company_id, user_id)
                        SELECT :company, unnest(CAST(:users AS uuid[]))
                        """)
                .param("company", company.value())
                .param("users", recipients.stream().map(UserId::value).toArray(UUID[]::new))
                .update();
    }

    @Override
    public void stop(CustomerCompanyId company) {
        jdbc.sql("DELETE FROM monthly_reports WHERE company_id = :company")
                .param("company", company.value())
                .update();
    }

    @Override
    public List<ReportSchedule> schedules() {
        return jdbc.sql("""
                        SELECT r.company_id, c.name, r.send_day, r.sent_through
                        FROM monthly_reports r JOIN customer_companies c ON c.id = r.company_id
                        ORDER BY r.company_id
                        """)
                .query((rs, row) -> new ReportSchedule(
                        new CustomerCompanyId(rs.getObject("company_id", UUID.class)),
                        rs.getString("name"),
                        new SendDay(rs.getInt("send_day")),
                        YearMonth.from(rs.getObject("sent_through", LocalDate.class))))
                .list();
    }

    @Override
    public List<User> recipients(CustomerCompanyId company) {
        return jdbc.sql("""
                        SELECT u.id, u.email, u.display_name, u.role FROM monthly_report_recipients r
                        JOIN users u ON u.id = r.user_id
                        WHERE r.company_id = :company AND\s""" + ACTIVE_CUSTOMERS_OF_THE_COMPANY + " ORDER BY u.id")
                .param("company", company.value())
                .query((rs, row) -> new User(
                        new UserId(rs.getObject("id", UUID.class)),
                        new EmailAddress(rs.getString("email")),
                        rs.getString("display_name"),
                        Role.valueOf(rs.getString("role"))))
                .list();
    }

    @Override
    public void markSent(CustomerCompanyId company, YearMonth month) {
        jdbc.sql("UPDATE monthly_reports SET sent_through = :month WHERE company_id = :company")
                .param("company", company.value())
                .param("month", month.atDay(1))
                .update();
    }

    private static Participant participant(ResultSet rs, int row) throws SQLException {
        return new Participant(new UserId(rs.getObject("id", UUID.class)), rs.getString("display_name"));
    }
}
