package com.example.backend.servicedesk.delegation.infrastructure;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.delegation.application.ApprovalDelegations;
import com.example.backend.servicedesk.delegation.domain.ApprovalDelegation;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcApprovalDelegations implements ApprovalDelegations {

    private static final String SELECT = """
            SELECT d.user_id, d.delegate_id, u.display_name AS delegate_name
            FROM approval_delegations d
            JOIN users u ON u.id = d.delegate_id AND u.role <> 'CUSTOMER' AND u.deactivated_at IS NULL
            """;

    private final JdbcClient jdbc;

    JdbcApprovalDelegations(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ApprovalDelegation> findBy(UserId delegator) {
        return jdbc.sql(SELECT + "WHERE d.user_id = :delegator")
                .param("delegator", delegator.value())
                .query(JdbcApprovalDelegations::map)
                .optional();
    }

    @Override
    public List<ApprovalDelegation> findByDelegators(Collection<UserId> delegators) {
        return jdbc.sql(SELECT + "WHERE d.user_id = ANY(:delegators)")
                .param("delegators", delegators.stream().map(UserId::value).toArray(UUID[]::new))
                .query(JdbcApprovalDelegations::map)
                .list();
    }

    @Override
    public void save(UserId delegator, UserId delegate) {
        jdbc.sql("""
                        INSERT INTO approval_delegations (user_id, delegate_id) VALUES (:delegator, :delegate)
                        ON CONFLICT (user_id) DO UPDATE SET delegate_id = EXCLUDED.delegate_id
                        """)
                .param("delegator", delegator.value())
                .param("delegate", delegate.value())
                .update();
    }

    @Override
    public int clear(UserId delegator) {
        return jdbc.sql("DELETE FROM approval_delegations WHERE user_id = :delegator")
                .param("delegator", delegator.value())
                .update();
    }

    private static ApprovalDelegation map(ResultSet rs, int row) throws SQLException {
        return new ApprovalDelegation(
                new UserId(rs.getObject("user_id", UUID.class)),
                new Participant(new UserId(rs.getObject("delegate_id", UUID.class)), rs.getString("delegate_name")));
    }
}
