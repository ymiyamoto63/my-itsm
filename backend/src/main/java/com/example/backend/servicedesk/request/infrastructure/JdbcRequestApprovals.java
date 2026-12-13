package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.workflow.domain.ApprovalStep;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.application.RequestApprovals;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestApprovals implements RequestApprovals {

    private final JdbcClient jdbc;

    JdbcRequestApprovals(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void open(RequestId request, StatusId status, ApprovalStep step) {
        UUID approval = jdbc.sql("""
                        INSERT INTO request_approvals
                            (request_id, status_id, approved_status_id, declined_status_id, approvals_needed)
                        VALUES (:request, :status, :approved, :declined, :needed)
                        RETURNING id
                        """)
                .param("request", request.value())
                .param("needed", step.needed())
                .param("status", status.value())
                .param("approved", step.approved().value())
                .param("declined", step.declined().value())
                .query(UUID.class)
                .single();
        jdbc.sql("""
                        INSERT INTO request_approval_approvers (approval_id, user_id)
                        SELECT :approval, unnest(:approvers)
                        """)
                .param("approval", approval)
                .param(
                        "approvers",
                        step.approvers().stream()
                                .map(approver -> approver.participant().id().value())
                                .toArray(UUID[]::new))
                .update();
    }

    @Override
    public void lock(RequestId request) {
        jdbc.sql("SELECT id FROM request_approvals WHERE request_id = :request FOR UPDATE")
                .param("request", request.value())
                .query(UUID.class)
                .list();
    }

    @Override
    public Set<UserId> approversWhoMayDecide(RequestId request) {
        return jdbc.sql(ApproverScope.within("""
                        SELECT ap.user_id
                        FROM request_approvals a
                        JOIN service_requests r ON r.id = a.request_id
                        JOIN request_approval_approvers ap ON ap.approval_id = a.id
                        WHERE a.request_id = :request AND MAY_DECIDE(ap)
                        """))
                .param("request", request.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .set();
    }

    @Override
    public void approve(RequestId request, UserId approver, UserId decidedBy, Instant at) {
        jdbc.sql("""
                        UPDATE request_approval_approvers ap
                        SET approved_at = :at, decided_by = :decidedBy
                        FROM request_approvals a
                        WHERE ap.approval_id = a.id AND a.request_id = :request AND ap.user_id = :approver
                        """)
                .param("request", request.value())
                .param("approver", approver.value())
                .param("decidedBy", decidedBy.value())
                .param("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                .update();
    }

    @Override
    public void addApprover(RequestId request, UserId approver) {
        jdbc.sql("""
                        INSERT INTO request_approval_approvers (approval_id, user_id)
                        SELECT id, :approver FROM request_approvals WHERE request_id = :request
                        """)
                .param("request", request.value())
                .param("approver", approver.value())
                .update();
    }

    @Override
    public void removeApprover(RequestId request, UserId approver) {
        jdbc.sql("""
                        DELETE FROM request_approval_approvers ap
                        USING request_approvals a
                        WHERE ap.approval_id = a.id AND a.request_id = :request AND ap.user_id = :approver
                        """)
                .param("request", request.value())
                .param("approver", approver.value())
                .update();
    }

    @Override
    public void close(RequestId request) {
        jdbc.sql("DELETE FROM request_approvals WHERE request_id = :request")
                .param("request", request.value())
                .update();
    }
}
