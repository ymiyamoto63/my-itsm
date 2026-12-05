package com.example.backend.platform.itservice.infrastructure;

import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.domain.BusinessCalendar;
import com.example.backend.platform.itservice.domain.Holiday;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.WorkingDay;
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
    public BusinessCalendar find(ItServiceId itService) {
        String zone = jdbc.sql("SELECT time_zone FROM service_calendars WHERE service_id = :itService")
                .param("itService", itService.value())
                .query(String.class)
                .single();
        var workingDays = jdbc.sql("""
                        SELECT day_of_week, start_time, end_time
                        FROM service_working_hours
                        WHERE service_id = :itService
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new WorkingDay(
                        DayOfWeek.valueOf(rs.getString("day_of_week")),
                        rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class)))
                .list();
        var holidays = jdbc.sql("SELECT date, name FROM service_holidays WHERE service_id = :itService")
                .param("itService", itService.value())
                .query((rs, rowNum) -> new Holiday(rs.getObject("date", LocalDate.class), rs.getString("name")))
                .list();
        return new BusinessCalendar(ZoneId.of(zone), workingDays, holidays);
    }

    @Override
    public void save(ItServiceId itService, BusinessCalendar calendar) {
        jdbc.sql("DELETE FROM service_calendars WHERE service_id = :itService")
                .param("itService", itService.value())
                .update();
        jdbc.sql("INSERT INTO service_calendars (service_id, time_zone) VALUES (:itService, :zone)")
                .param("itService", itService.value())
                .param("zone", calendar.zone().getId())
                .update();
        for (WorkingDay day : calendar.workingDays()) {
            jdbc.sql("""
                            INSERT INTO service_working_hours (service_id, day_of_week, start_time, end_time)
                            VALUES (:itService, :day, :start, :end)
                            """)
                    .param("itService", itService.value())
                    .param("day", day.day().name())
                    .param("start", day.start())
                    .param("end", day.end())
                    .update();
        }
        for (Holiday holiday : calendar.holidays()) {
            jdbc.sql("INSERT INTO service_holidays (service_id, date, name) VALUES (:itService, :date, :name)")
                    .param("itService", itService.value())
                    .param("date", holiday.date())
                    .param("name", holiday.name())
                    .update();
        }
    }
}
