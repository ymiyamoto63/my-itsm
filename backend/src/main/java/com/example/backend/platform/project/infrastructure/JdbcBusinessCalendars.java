package com.example.backend.platform.project.infrastructure;

import com.example.backend.platform.project.application.BusinessCalendars;
import com.example.backend.platform.project.domain.BusinessCalendar;
import com.example.backend.platform.project.domain.Holiday;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.WorkingDay;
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
    public BusinessCalendar find(ProjectId project) {
        String zone = jdbc.sql("SELECT time_zone FROM project_calendars WHERE project_id = :project")
                .param("project", project.value())
                .query(String.class)
                .single();
        var workingDays = jdbc.sql("""
                        SELECT day_of_week, start_time, end_time
                        FROM project_working_hours
                        WHERE project_id = :project
                        """)
                .param("project", project.value())
                .query((rs, rowNum) -> new WorkingDay(
                        DayOfWeek.valueOf(rs.getString("day_of_week")),
                        rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class)))
                .list();
        var holidays = jdbc.sql("SELECT date, name FROM project_holidays WHERE project_id = :project")
                .param("project", project.value())
                .query((rs, rowNum) -> new Holiday(rs.getObject("date", LocalDate.class), rs.getString("name")))
                .list();
        return new BusinessCalendar(ZoneId.of(zone), workingDays, holidays);
    }

    @Override
    public void save(ProjectId project, BusinessCalendar calendar) {
        jdbc.sql("DELETE FROM project_calendars WHERE project_id = :project")
                .param("project", project.value())
                .update();
        jdbc.sql("INSERT INTO project_calendars (project_id, time_zone) VALUES (:project, :zone)")
                .param("project", project.value())
                .param("zone", calendar.zone().getId())
                .update();
        for (WorkingDay day : calendar.workingDays()) {
            jdbc.sql("""
                            INSERT INTO project_working_hours (project_id, day_of_week, start_time, end_time)
                            VALUES (:project, :day, :start, :end)
                            """)
                    .param("project", project.value())
                    .param("day", day.day().name())
                    .param("start", day.start())
                    .param("end", day.end())
                    .update();
        }
        for (Holiday holiday : calendar.holidays()) {
            jdbc.sql("INSERT INTO project_holidays (project_id, date, name) VALUES (:project, :date, :name)")
                    .param("project", project.value())
                    .param("date", holiday.date())
                    .param("name", holiday.name())
                    .update();
        }
    }
}
