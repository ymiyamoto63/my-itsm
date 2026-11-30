package com.example.backend.request.infrastructure;

import com.example.backend.request.application.RequestApprovals;
import com.example.backend.request.domain.RequestId;
import com.example.backend.workflow.domain.ApprovalStep;
import com.example.backend.workflow.domain.StatusId;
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
                        INSERT INTO request_approvals (request_id, status_id, approved_status_id, declined_status_id)
                        VALUES (:request, :status, :approved, :declined)
                        RETURNING id
                        """)
                .param("request", request.value())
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
    public void close(RequestId request) {
        jdbc.sql("DELETE FROM request_approvals WHERE request_id = :request")
                .param("request", request.value())
                .update();
    }
}
