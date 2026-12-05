package com.example.backend.analytics.worklog.infrastructure;

import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.analytics.worklog.application.WorkLogs;
import com.example.backend.analytics.worklog.domain.WorkLog;
import com.example.backend.analytics.worklog.domain.WorkLogDraft;
import com.example.backend.analytics.worklog.domain.WorkLogId;
import com.example.backend.analytics.worklog.domain.WorkReport;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcWorkLogs implements WorkLogs {

    static final int REPORTED_REQUESTS = 100;

    private static final String SELECT = """
            SELECT w.id, w.author_id, u.display_name, w.minutes, w.worked_on, w.note
            FROM work_logs w JOIN users u ON u.id = w.author_id
            """;

    private final JdbcClient jdbc;

    JdbcWorkLogs(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<WorkLog> findFor(RequestId request) {
        return jdbc.sql(SELECT + " WHERE w.request_id = :request ORDER BY w.worked_on DESC, w.id DESC")
                .param("request", request.value())
                .query(JdbcWorkLogs::map)
                .list();
    }

    @Override
    public int countFor(RequestId request) {
        return jdbc.sql("SELECT count(*) FROM work_logs WHERE request_id = :request")
                .param("request", request.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public Optional<WorkLog> findById(WorkLogId id) {
        return jdbc.sql(SELECT + " WHERE w.id = :id")
                .param("id", id.value())
                .query(JdbcWorkLogs::map)
                .optional();
    }

    @Override
    public WorkLog insert(RequestId request, UserId author, WorkLogDraft draft) {
        UUID id = jdbc.sql("""
                        INSERT INTO work_logs (request_id, author_id, minutes, worked_on, note)
                        VALUES (:request, :author, :minutes, :workedOn, :note)
                        RETURNING id
                        """)
                .param("request", request.value())
                .param("author", author.value())
                .param("minutes", draft.minutes())
                .param("workedOn", draft.workedOn())
                .param("note", draft.note())
                .query(UUID.class)
                .single();
        return findById(new WorkLogId(id)).orElseThrow();
    }

    @Override
    public WorkLog update(WorkLogId id, WorkLogDraft draft) {
        jdbc.sql("UPDATE work_logs SET minutes = :minutes, worked_on = :workedOn, note = :note WHERE id = :id")
                .param("id", id.value())
                .param("minutes", draft.minutes())
                .param("workedOn", draft.workedOn())
                .param("note", draft.note())
                .update();
        return findById(id).orElseThrow();
    }

    @Override
    public void delete(WorkLogId id) {
        jdbc.sql("DELETE FROM work_logs WHERE id = :id").param("id", id.value()).update();
    }

    @Override
    public WorkReport report(SupportDeskId supportDesk, ReportPeriod period) {
        List<WorkReport.PersonTotal> people = jdbc.sql("""
                        SELECT w.author_id, u.display_name, sum(w.minutes) AS minutes, count(*) AS entries
                        FROM work_logs w
                        JOIN service_requests r ON r.id = w.request_id
                        JOIN users u ON u.id = w.author_id
                        WHERE r.support_desk_id = :supportDesk AND w.worked_on BETWEEN :first AND :last
                        GROUP BY w.author_id, u.display_name
                        ORDER BY minutes DESC, u.display_name, w.author_id
                        """)
                .param("supportDesk", supportDesk.value())
                .param("first", period.first())
                .param("last", period.last())
                .query((rs, row) ->
                        new WorkReport.PersonTotal(participant(rs), rs.getInt("minutes"), rs.getInt("entries")))
                .list();
        List<WorkReport.RequestTotal> requests = jdbc.sql("""
                        SELECT p.key, r.number, r.summary, sum(w.minutes) AS minutes
                        FROM work_logs w
                        JOIN service_requests r ON r.id = w.request_id
                        JOIN support_desks p ON p.id = r.support_desk_id
                        WHERE r.support_desk_id = :supportDesk AND w.worked_on BETWEEN :first AND :last
                        GROUP BY p.key, r.number, r.summary
                        ORDER BY minutes DESC, r.number
                        LIMIT :limit
                        """)
                .param("supportDesk", supportDesk.value())
                .param("first", period.first())
                .param("last", period.last())
                .param("limit", REPORTED_REQUESTS)
                .query((rs, row) -> new WorkReport.RequestTotal(
                        new RequestKey(new SupportDeskKey(rs.getString("key")), rs.getInt("number")),
                        rs.getString("summary"),
                        rs.getInt("minutes")))
                .list();
        return new WorkReport(people, requests);
    }

    private static Participant participant(ResultSet rs) throws SQLException {
        return new Participant(new UserId(rs.getObject("author_id", UUID.class)), rs.getString("display_name"));
    }

    private static WorkLog map(ResultSet rs, int rowNum) throws SQLException {
        return new WorkLog(
                new WorkLogId(rs.getObject("id", UUID.class)),
                participant(rs),
                new WorkLogDraft(
                        rs.getInt("minutes"), rs.getObject("worked_on", LocalDate.class), rs.getString("note")));
    }
}
