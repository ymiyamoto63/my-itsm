package com.example.backend.request.infrastructure;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.application.RequestActivities;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestActivities implements RequestActivities {

    private enum Kind {
        STATUS_CHANGED,
        ASSIGNEE_CHANGED,
        PRIORITY_CHANGED,
        COMMENTED
    }

    private record Row(
            Kind kind,
            @Nullable String from,
            @Nullable String to,
            @Nullable String body,
            boolean internal) {}

    private final JdbcClient jdbc;

    JdbcRequestActivities(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(RequestId request, UserId actor, ActivityChange change) {
        Row row = toRow(change);
        jdbc.sql("""
                        INSERT INTO request_activity (request_id, actor_id, kind, from_value, to_value, body, internal)
                        VALUES (:request, :actor, :kind, :from, :to, :body, :internal)
                        """)
                .param("request", request.value())
                .param("actor", actor.value())
                .param("kind", row.kind().name())
                .param("from", row.from())
                .param("to", row.to())
                .param("body", row.body())
                .param("internal", row.internal())
                .update();
    }

    @Override
    public List<Activity> findByRequest(RequestId request) {
        return jdbc.sql("""
                        SELECT a.kind, a.from_value, a.to_value, a.body, a.internal, a.created_at,
                               a.actor_id, actor.display_name AS actor_name,
                               from_user.display_name AS from_name, to_user.display_name AS to_name
                        FROM request_activity a
                        JOIN users actor ON actor.id = a.actor_id
                        LEFT JOIN users from_user ON a.kind = 'ASSIGNEE_CHANGED' AND from_user.id::text = a.from_value
                        LEFT JOIN users to_user ON a.kind = 'ASSIGNEE_CHANGED' AND to_user.id::text = a.to_value
                        WHERE a.request_id = :request
                        ORDER BY a.created_at, a.id
                        """)
                .param("request", request.value())
                .query(JdbcRequestActivities::map)
                .list();
    }

    private static Row toRow(ActivityChange change) {
        return switch (change) {
            case ActivityChange.StatusChanged(RequestStatus from, RequestStatus to) ->
                new Row(Kind.STATUS_CHANGED, from.name(), to.name(), null, false);
            case ActivityChange.AssigneeChanged(Participant from, Participant to) ->
                new Row(Kind.ASSIGNEE_CHANGED, idOf(from), idOf(to), null, false);
            case ActivityChange.PriorityChanged(Priority from, Priority to) ->
                new Row(Kind.PRIORITY_CHANGED, from.name(), to.name(), null, false);
            case ActivityChange.Commented(String body, boolean internal) ->
                new Row(Kind.COMMENTED, null, null, body, internal);
        };
    }

    private static @Nullable String idOf(@Nullable Participant participant) {
        return participant == null ? null : participant.id().value().toString();
    }

    private static Activity map(ResultSet rs, int rowNum) throws SQLException {
        String from = rs.getString("from_value");
        String to = rs.getString("to_value");
        ActivityChange change = switch (Kind.valueOf(rs.getString("kind"))) {
            case STATUS_CHANGED ->
                new ActivityChange.StatusChanged(
                        RequestStatus.valueOf(required(from)), RequestStatus.valueOf(required(to)));
            case ASSIGNEE_CHANGED ->
                new ActivityChange.AssigneeChanged(
                        participant(from, rs.getString("from_name")), participant(to, rs.getString("to_name")));
            case PRIORITY_CHANGED ->
                new ActivityChange.PriorityChanged(Priority.valueOf(required(from)), Priority.valueOf(required(to)));
            case COMMENTED -> new ActivityChange.Commented(required(rs.getString("body")), rs.getBoolean("internal"));
        };
        return new Activity(
                new Participant(new UserId(rs.getObject("actor_id", UUID.class)), rs.getString("actor_name")),
                change,
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }

    private static @Nullable Participant participant(@Nullable String id, @Nullable String name) {
        return id == null ? null : new Participant(new UserId(UUID.fromString(id)), required(name));
    }

    private static String required(@Nullable String value) {
        return Objects.requireNonNull(value, "request_activity row is missing a value its kind requires");
    }
}
