package com.example.backend.alerting.oncall.infrastructure;

import com.example.backend.alerting.oncall.application.OnCallRotations;
import com.example.backend.alerting.oncall.domain.OnCallOverride;
import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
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
    public Optional<OnCallRotation> find(ItServiceId itService) {
        List<UserId> members = jdbc.sql(
                        "SELECT user_id FROM on_call_members WHERE service_id = :itService ORDER BY position")
                .param("itService", itService.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
        List<OnCallOverride> overrides = jdbc.sql("""
                        SELECT user_id, starts_at, ends_at
                        FROM on_call_overrides
                        WHERE service_id = :itService
                        ORDER BY id
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new OnCallOverride(
                        new UserId(rs.getObject("user_id", UUID.class)),
                        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        rs.getObject("ends_at", OffsetDateTime.class).toInstant()))
                .list();
        return jdbc.sql("SELECT first_handoff, shift_days FROM on_call_rotations WHERE service_id = :itService")
                .param("itService", itService.value())
                .query((rs, rowNum) -> new OnCallRotation(
                        rs.getObject("first_handoff", LocalDateTime.class),
                        rs.getInt("shift_days"),
                        members,
                        overrides))
                .optional();
    }

    @Override
    public void save(ItServiceId itService, OnCallRotation rotation) {
        delete(itService);
        jdbc.sql("""
                        INSERT INTO on_call_rotations (service_id, first_handoff, shift_days)
                        VALUES (:itService, :handoff, :days)
                        """)
                .param("itService", itService.value())
                .param("handoff", rotation.firstHandoff())
                .param("days", rotation.shiftDays())
                .update();
        List<UserId> members = rotation.members();
        for (int position = 0; position < members.size(); position++) {
            jdbc.sql(
                            "INSERT INTO on_call_members (service_id, position, user_id) VALUES (:itService, :position, :user)")
                    .param("itService", itService.value())
                    .param("position", position)
                    .param("user", members.get(position).value())
                    .update();
        }
        for (OnCallOverride override : rotation.overrides()) {
            jdbc.sql("""
                            INSERT INTO on_call_overrides (service_id, user_id, starts_at, ends_at)
                            VALUES (:itService, :user, :start, :end)
                            """)
                    .param("itService", itService.value())
                    .param("user", override.user().value())
                    .param("start", OffsetDateTime.ofInstant(override.startsAt(), ZoneOffset.UTC))
                    .param("end", OffsetDateTime.ofInstant(override.endsAt(), ZoneOffset.UTC))
                    .update();
        }
    }

    @Override
    public boolean delete(ItServiceId itService) {
        return jdbc.sql("DELETE FROM on_call_rotations WHERE service_id = :itService")
                        .param("itService", itService.value())
                        .update()
                > 0;
    }
}
