package com.example.backend.integration.digest.infrastructure;

import com.example.backend.integration.digest.application.Digests;
import com.example.backend.integration.digest.domain.DigestSetting;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.team.domain.TeamId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDigests implements Digests {

    private final JdbcClient jdbc;

    JdbcDigests(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<DigestSetting> find(UserId staff) {
        return jdbc.sql("SELECT * FROM staff_digests WHERE user_id = :staff")
                .param("staff", staff.value())
                .query(JdbcDigests::setting)
                .optional();
    }

    @Override
    public void save(UserId staff, DigestSetting setting) {
        jdbc.sql("""
                        INSERT INTO staff_digests (user_id, send_at, assigned, team_unassigned, sla)
                        VALUES (:staff, :sendAt, :assigned, :teamUnassigned, :sla)
                        ON CONFLICT (user_id) DO UPDATE SET send_at = EXCLUDED.send_at, assigned = EXCLUDED.assigned,
                            team_unassigned = EXCLUDED.team_unassigned, sla = EXCLUDED.sla
                        """)
                .param("staff", staff.value())
                .param("sendAt", setting.sendAt())
                .param("assigned", setting.assigned())
                .param("teamUnassigned", setting.teamUnassigned())
                .param("sla", setting.sla())
                .update();
    }

    @Override
    public void delete(UserId staff) {
        jdbc.sql("DELETE FROM staff_digests WHERE user_id = :staff")
                .param("staff", staff.value())
                .update();
    }

    @Override
    public List<Subscription> subscriptions() {
        return jdbc.sql("SELECT * FROM staff_digests ORDER BY user_id")
                .query((rs, row) -> new Subscription(new UserId(rs.getObject("user_id", UUID.class)), setting(rs, row)))
                .list();
    }

    @Override
    public boolean claim(UserId staff, LocalDate day) {
        return jdbc.sql("""
                        UPDATE staff_digests SET sent_on = :day
                        WHERE user_id = :staff AND (sent_on IS NULL OR sent_on < :day)
                        """).param("staff", staff.value()).param("day", day).update() == 1;
    }

    @Override
    public boolean claim(TeamId team, LocalDate day) {
        return jdbc.sql("""
                        INSERT INTO team_digests (team_id, sent_on) VALUES (:team, :day)
                        ON CONFLICT (team_id) DO UPDATE SET sent_on = EXCLUDED.sent_on
                        WHERE team_digests.sent_on < EXCLUDED.sent_on
                        """).param("team", team.value()).param("day", day).update() == 1;
    }

    private static DigestSetting setting(ResultSet rs, int row) throws SQLException {
        return new DigestSetting(
                rs.getObject("send_at", LocalTime.class),
                rs.getBoolean("assigned"),
                rs.getBoolean("team_unassigned"),
                rs.getBoolean("sla"));
    }
}
