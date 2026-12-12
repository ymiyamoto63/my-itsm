package com.example.backend.servicedesk.recurringwork.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.recurringwork.application.RecurringWorks;
import com.example.backend.servicedesk.recurringwork.domain.Frequency;
import com.example.backend.servicedesk.recurringwork.domain.HolidayPolicy;
import com.example.backend.servicedesk.recurringwork.domain.Recurrence;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWork;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkId;
import com.example.backend.servicedesk.request.domain.Priority;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRecurringWorks implements RecurringWorks {

    private static final String COLUMNS = """
            w.id, w.request_type_id, w.summary, w.details, w.reporter_id, w.priority, w.frequency, w.weekday,
            w.month_day, w.interval_months, w.time_of_day, w.starts_on, w.ends_on, w.holiday_policy, w.enabled,
            w.next_run_at""";

    private final JdbcClient jdbc;

    JdbcRecurringWorks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Scheduled> list(ItServiceId itService) {
        return jdbc.sql("SELECT " + COLUMNS + ", u.display_name FROM recurring_works w"
                        + " JOIN users u ON u.id = w.reporter_id"
                        + " WHERE w.service_id = :service ORDER BY w.summary, w.id")
                .param("service", itService.value())
                .query((rs, row) -> new Scheduled(
                        work(rs),
                        rs.getString("display_name"),
                        instant(rs.getObject("next_run_at", OffsetDateTime.class))))
                .list();
    }

    @Override
    public Optional<RecurringWork> find(ItServiceId itService, RecurringWorkId id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM recurring_works w WHERE w.service_id = :service AND w.id = :id")
                .param("service", itService.value())
                .param("id", id.value())
                .query((rs, row) -> work(rs))
                .optional();
    }

    @Override
    public int count(ItServiceId itService) {
        return jdbc.sql("SELECT count(*) FROM recurring_works WHERE service_id = :service")
                .param("service", itService.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public void save(ItServiceId itService, RecurringWork work, @Nullable Instant nextRunAt) {
        Recurrence recurrence = work.recurrence();
        DayOfWeek weekday = recurrence.weekday();
        jdbc.sql("""
                        INSERT INTO recurring_works (id, service_id, request_type_id, summary, details, reporter_id,
                            priority, frequency, weekday, month_day, interval_months, time_of_day, starts_on, ends_on,
                            holiday_policy, enabled, next_run_at)
                        VALUES (:id, :service, :type, :summary, :details, :reporter, :priority, :frequency, :weekday,
                            :monthDay, :interval, :time, :startsOn, :endsOn, :holidays, :enabled, :nextRunAt)
                        ON CONFLICT (id) DO UPDATE SET request_type_id = EXCLUDED.request_type_id,
                            summary = EXCLUDED.summary, details = EXCLUDED.details,
                            reporter_id = EXCLUDED.reporter_id, priority = EXCLUDED.priority,
                            frequency = EXCLUDED.frequency, weekday = EXCLUDED.weekday,
                            month_day = EXCLUDED.month_day, interval_months = EXCLUDED.interval_months,
                            time_of_day = EXCLUDED.time_of_day, starts_on = EXCLUDED.starts_on,
                            ends_on = EXCLUDED.ends_on, holiday_policy = EXCLUDED.holiday_policy,
                            enabled = EXCLUDED.enabled, next_run_at = EXCLUDED.next_run_at
                        """)
                .param("id", work.id().value())
                .param("service", itService.value())
                .param("type", work.requestType().value())
                .param("summary", work.summary())
                .param("details", work.details())
                .param("reporter", work.reporter().value())
                .param("priority", work.priority().name())
                .param("frequency", recurrence.frequency().name())
                .param("weekday", weekday == null ? null : weekday.name())
                .param("monthDay", recurrence.monthDay())
                .param("interval", recurrence.intervalMonths())
                .param("time", recurrence.time())
                .param("startsOn", recurrence.startsOn())
                .param("endsOn", recurrence.endsOn())
                .param("holidays", recurrence.holidays().name())
                .param("enabled", work.enabled())
                .param("nextRunAt", nextRunAt == null ? null : nextRunAt.atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void remove(RecurringWorkId id) {
        jdbc.sql("DELETE FROM recurring_works WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    @Override
    public List<Due> due(Instant now) {
        return jdbc.sql("SELECT " + COLUMNS + ", s.id AS service_id, s.key AS service_key FROM recurring_works w"
                        + " JOIN services s ON s.id = w.service_id"
                        + " WHERE w.enabled AND w.next_run_at <= :now ORDER BY w.next_run_at, w.id")
                .param("now", now.atOffset(ZoneOffset.UTC))
                .query((rs, row) -> new Due(
                        work(rs),
                        new ItServiceId(rs.getObject("service_id", UUID.class)),
                        new ItServiceKey(rs.getString("service_key")),
                        rs.getObject("next_run_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    @Override
    public boolean advance(RecurringWorkId id, Instant from, @Nullable Instant to) {
        return jdbc.sql(
                                "UPDATE recurring_works SET next_run_at = :to WHERE id = :id AND enabled AND next_run_at = :from")
                        .param("id", id.value())
                        .param("from", from.atOffset(ZoneOffset.UTC))
                        .param("to", to == null ? null : to.atOffset(ZoneOffset.UTC))
                        .update()
                == 1;
    }

    private static RecurringWork work(ResultSet rs) throws SQLException {
        String weekday = rs.getString("weekday");
        int monthDay = rs.getInt("month_day");
        boolean noMonthDay = rs.wasNull();
        LocalDate endsOn = rs.getObject("ends_on", LocalDate.class);
        return new RecurringWork(
                new RecurringWorkId(rs.getObject("id", UUID.class)),
                new RequestTypeId(rs.getObject("request_type_id", UUID.class)),
                rs.getString("summary"),
                rs.getString("details"),
                new UserId(rs.getObject("reporter_id", UUID.class)),
                Priority.valueOf(rs.getString("priority")),
                new Recurrence(
                        Frequency.valueOf(rs.getString("frequency")),
                        weekday == null ? null : DayOfWeek.valueOf(weekday),
                        noMonthDay ? null : monthDay,
                        rs.getInt("interval_months"),
                        rs.getObject("time_of_day", LocalTime.class),
                        rs.getObject("starts_on", LocalDate.class),
                        endsOn,
                        HolidayPolicy.valueOf(rs.getString("holiday_policy"))),
                rs.getBoolean("enabled"));
    }

    private static @Nullable Instant instant(@Nullable OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }
}
