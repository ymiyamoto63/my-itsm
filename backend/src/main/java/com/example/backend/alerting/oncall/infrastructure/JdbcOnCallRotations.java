package com.example.backend.alerting.oncall.infrastructure;

import com.example.backend.alerting.oncall.application.OnCallRotations;
import com.example.backend.alerting.oncall.domain.OnCallOverride;
import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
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
    public Optional<OnCallRotation> find(SupportDeskId supportDesk) {
        List<UserId> members = jdbc.sql(
                        "SELECT user_id FROM on_call_members WHERE support_desk_id = :supportDesk ORDER BY position")
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        List<OnCallOverride> overrides = jdbc.sql("""
                        SELECT user_id, starts_at, ends_at
                        FROM on_call_overrides
                        WHERE support_desk_id = :supportDesk
                        ORDER BY id
                        """)
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new OnCallOverride(
                        new UserId(rs.getObject("user_id", UUID.class)),
                        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("ends_at", OffsetDateTime.class).toInstant()))
                .list();
        return jdbc.sql("SELECT first_handoff, shift_days FROM on_call_rotations WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new OnCallRotation(
                        rs.getObject("first_handoff", LocalDateTime.class),
                        rs.getInt("shift_days"),
                        members,
                        overrides))
                .optional();
    }

    @Override
    public void save(SupportDeskId supportDesk, OnCallRotation rotation) {
        delete(supportDesk);
        jdbc.sql("""
                        INSERT INTO on_call_rotations (support_desk_id, first_handoff, shift_days)
                        VALUES (:supportDesk, :handoff, :days)
                        """)
                .param("supportDesk", supportDesk.value())
                .param("handoff", rotation.firstHandoff())
                .param("days", rotation.shiftDays())
                .update();
        List<UserId> members = rotation.members();
        for (int position = 0; position < members.size(); position++) {
            jdbc.sql(
                            "INSERT INTO on_call_members (support_desk_id, position, user_id) VALUES (:supportDesk, :position, :user)")
                    .param("supportDesk", supportDesk.value())
                    .param("position", position)
                    .param("user", members.get(position).value())
                    .update();
        }
        for (OnCallOverride override : rotation.overrides()) {
            jdbc.sql("""
                            INSERT INTO on_call_overrides (support_desk_id, user_id, starts_at, ends_at)
                            VALUES (:supportDesk, :user, :start, :end)
                            """)
                    .param("supportDesk", supportDesk.value())
                    .param("user", override.user().value())
                    .param("start", OffsetDateTime.ofInstant(override.startsAt(), ZoneOffset.UTC))
                    .param("end", OffsetDateTime.ofInstant(override.endsAt(), ZoneOffset.UTC))
                    .update();
        }
    }

    @Override
    public boolean delete(SupportDeskId supportDesk) {
        return jdbc.sql("DELETE FROM on_call_rotations WHERE support_desk_id = :supportDesk")
                        .param("supportDesk", supportDesk.value())
                        .update()
                > 0;
    }
}
