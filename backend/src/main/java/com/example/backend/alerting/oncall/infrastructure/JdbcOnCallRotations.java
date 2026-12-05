package com.example.backend.alerting.oncall.infrastructure;

import com.example.backend.alerting.oncall.application.OnCallRotations;
import com.example.backend.alerting.oncall.domain.OnCallOverride;
import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.UserId;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOnCallRotations implements OnCallRotations {

    private final JdbcClient jdbc;

    JdbcOnCallRotations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<OnCallRotation> find(DepartmentId department) {
        List<UserId> members = jdbc.sql(
                        "SELECT user_id FROM on_call_members WHERE department_id = :department ORDER BY position")
                .param("department", department.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        List<OnCallOverride> overrides = jdbc.sql("""
                        SELECT user_id, starts_at, ends_at
                        FROM on_call_overrides
                        WHERE department_id = :department
                        ORDER BY id
                        """)
                .param("department", department.value())
                .query((rs, rowNum) -> new OnCallOverride(
                        new UserId(rs.getObject("user_id", UUID.class)),
                        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("ends_at", OffsetDateTime.class).toInstant()))
                .list();
        return jdbc.sql("SELECT first_handoff, shift_days FROM on_call_rotations WHERE department_id = :department")
                .param("department", department.value())
                .query((rs, rowNum) -> new OnCallRotation(
                        rs.getObject("first_handoff", LocalDateTime.class),
                        rs.getInt("shift_days"),
                        members,
                        overrides))
                .optional();
    }

    @Override
    public void save(DepartmentId department, OnCallRotation rotation) {
        delete(department);
        jdbc.sql("""
                        INSERT INTO on_call_rotations (department_id, first_handoff, shift_days)
                        VALUES (:department, :handoff, :days)
                        """)
                .param("department", department.value())
                .param("handoff", rotation.firstHandoff())
                .param("days", rotation.shiftDays())
                .update();
        List<UserId> members = rotation.members();
        for (int position = 0; position < members.size(); position++) {
            jdbc.sql(
                            "INSERT INTO on_call_members (department_id, position, user_id) VALUES (:department, :position, :user)")
                    .param("department", department.value())
                    .param("position", position)
                    .param("user", members.get(position).value())
                    .update();
        }
        for (OnCallOverride override : rotation.overrides()) {
            jdbc.sql("""
                            INSERT INTO on_call_overrides (department_id, user_id, starts_at, ends_at)
                            VALUES (:department, :user, :start, :end)
                            """)
                    .param("department", department.value())
                    .param("user", override.user().value())
                    .param("start", OffsetDateTime.ofInstant(override.startsAt(), ZoneOffset.UTC))
                    .param("end", OffsetDateTime.ofInstant(override.endsAt(), ZoneOffset.UTC))
                    .update();
        }
    }

    @Override
    public boolean delete(DepartmentId department) {
        return jdbc.sql("DELETE FROM on_call_rotations WHERE department_id = :department")
                        .param("department", department.value())
                        .update()
                > 0;
    }
}
