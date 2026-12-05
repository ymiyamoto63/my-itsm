package com.example.backend.platform.supportdesk.infrastructure;

import com.example.backend.platform.supportdesk.application.BusinessCalendars;
import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.Holiday;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.WorkingDay;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcBusinessCalendars implements BusinessCalendars {

    private final JdbcClient jdbc;

    JdbcBusinessCalendars(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public BusinessCalendar find(SupportDeskId supportDesk) {
        String zone = jdbc.sql("SELECT time_zone FROM support_desk_calendars WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .query(String.class)
                .single();
        var workingDays = jdbc.sql("""
                        SELECT day_of_week, start_time, end_time
                        FROM support_desk_working_hours
                        WHERE support_desk_id = :supportDesk
                        """)
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new WorkingDay(
                        DayOfWeek.valueOf(rs.getString("day_of_week")),
                        rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class)))
                .list();
        var holidays = jdbc.sql("SELECT date, name FROM support_desk_holidays WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new Holiday(rs.getObject("date", LocalDate.class), rs.getString("name")))
                .list();
        return new BusinessCalendar(ZoneId.of(zone), workingDays, holidays);
    }

    @Override
    public void save(SupportDeskId supportDesk, BusinessCalendar calendar) {
        jdbc.sql("DELETE FROM support_desk_calendars WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .update();
        jdbc.sql("INSERT INTO support_desk_calendars (support_desk_id, time_zone) VALUES (:supportDesk, :zone)")
                .param("supportDesk", supportDesk.value())
                .param("zone", calendar.zone().getId())
                .update();
        for (WorkingDay day : calendar.workingDays()) {
            jdbc.sql("""
                            INSERT INTO support_desk_working_hours (support_desk_id, day_of_week, start_time, end_time)
                            VALUES (:supportDesk, :day, :start, :end)
                            """)
                    .param("supportDesk", supportDesk.value())
                    .param("day", day.day().name())
                    .param("start", day.start())
                    .param("end", day.end())
                    .update();
        }
        for (Holiday holiday : calendar.holidays()) {
            jdbc.sql(
                            "INSERT INTO support_desk_holidays (support_desk_id, date, name) VALUES (:supportDesk, :date, :name)")
                    .param("supportDesk", supportDesk.value())
                    .param("date", holiday.date())
                    .param("name", holiday.name())
                    .update();
        }
    }
}
