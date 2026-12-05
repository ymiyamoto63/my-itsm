package com.example.backend.platform.workflow.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.platform.workflow.domain.ApprovalScope;
import com.example.backend.platform.workflow.domain.ApprovalStep;
import com.example.backend.platform.workflow.domain.Approver;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowDraft;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcItServiceWorkflows implements ItServiceWorkflows {

    private final JdbcClient jdbc;

    JdbcItServiceWorkflows(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record StatusRow(WorkflowStatus status, boolean initial) {}

    @Override
    public Workflow find(ItServiceKey itService) {
        List<StatusRow> rows = jdbc.sql("""
                        SELECT s.id, s.name, s.category, s.initial
                        FROM workflow_statuses s
                        JOIN services p ON p.id = s.service_id
                        WHERE p.key = :itService
                        ORDER BY s.position
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new StatusRow(
                        new WorkflowStatus(
                                new StatusId(rs.getObject("id", UUID.class)),
                                rs.getString("name"),
                                StatusCategory.valueOf(rs.getString("category"))),
                        rs.getBoolean("initial")))
                .list();
        Set<Workflow.Transition> transitions = new HashSet<>(jdbc.sql("""
                        SELECT t.from_status_id, t.to_status_id
                        FROM workflow_transitions t
                        JOIN services p ON p.id = t.service_id
                        WHERE p.key = :itService
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new Workflow.Transition(
                        new StatusId(rs.getObject("from_status_id", UUID.class)),
                        new StatusId(rs.getObject("to_status_id", UUID.class))))
                .list());
        StatusId initial = rows.stream()
                .filter(StatusRow::initial)
                .map(row -> row.status().id())
                .findFirst()
                .orElseThrow();
        return new Workflow(rows.stream().map(StatusRow::status).toList(), initial, transitions, approvals(itService));
    }

    private record ApproverRow(
            StatusId status,
            int needed,
            StatusId approved,
            StatusId declined,
            ApprovalScope scope,
            Approver approver) {}

    private Map<StatusId, ApprovalStep> approvals(ItServiceKey itService) {
        List<ApproverRow> rows = jdbc.sql("""
                        SELECT s.id, s.approvals_needed, s.approved_status_id, s.declined_status_id, s.approval_scope,
                               u.id AS user_id, u.display_name, u.email
                        FROM workflow_statuses s
                        JOIN services p ON p.id = s.service_id
                        JOIN workflow_status_approvers a ON a.status_id = s.id
                        JOIN users u ON u.id = a.user_id
                        WHERE p.key = :itService AND s.approved_status_id IS NOT NULL
                        ORDER BY u.display_name, u.id
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new ApproverRow(
                        new StatusId(rs.getObject("id", UUID.class)),
                        rs.getInt("approvals_needed"),
                        new StatusId(rs.getObject("approved_status_id", UUID.class)),
                        new StatusId(rs.getObject("declined_status_id", UUID.class)),
                        ApprovalScope.valueOf(rs.getString("approval_scope")),
                        new Approver(
                                new Participant(
                                        new UserId(rs.getObject("user_id", UUID.class)), rs.getString("display_name")),
                                new EmailAddress(rs.getString("email")))))
                .list();
        return rows.stream().collect(Collectors.groupingBy(ApproverRow::status)).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> {
                    ApproverRow first = entry.getValue().getFirst();
                    return new ApprovalStep(
                            entry.getValue().stream().map(ApproverRow::approver).toList(),
                            first.needed(),
                            first.approved(),
                            first.declined(),
                            first.scope());
                }));
    }

    @Override
    public void save(ItServiceId itService, WorkflowDraft draft) {
        List<UUID> kept = draft.statuses().stream()
                .filter(status -> status.id() != null)
                .map(status -> status.id().value())
                .toList();
        int known = jdbc.sql("SELECT count(*) FROM workflow_statuses WHERE service_id = :itService AND id = ANY(:kept)")
                .param("itService", itService.value())
                .param("kept", kept.toArray(UUID[]::new))
                .query(Integer.class)
                .single();
        if (known != kept.size()) {
            throw new InvalidInputException("a status belongs to another workflow");
        }
        jdbc.sql("DELETE FROM workflow_transitions WHERE service_id = :itService")
                .param("itService", itService.value())
                .update();
        jdbc.sql("""
                        UPDATE workflow_statuses
                        SET initial = false, name = id::text, approved_status_id = NULL, declined_status_id = NULL,
                            approval_scope = 'EVERY_REQUEST', approvals_needed = 1
                        WHERE service_id = :itService
                        """).param("itService", itService.value()).update();
        try {
            jdbc.sql("DELETE FROM workflow_statuses WHERE service_id = :itService AND NOT id = ANY(:kept)")
                    .param("itService", itService.value())
                    .param("kept", kept.toArray(UUID[]::new))
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("a status that requests are in cannot be removed");
        }
        List<UUID> ids = new ArrayList<>();
        for (int position = 0; position < draft.statuses().size(); position++) {
            WorkflowDraft.StatusDraft status = draft.statuses().get(position);
            ids.add(jdbc.sql("""
                            INSERT INTO workflow_statuses (id, service_id, name, category, position, initial)
                            VALUES (COALESCE(:id, uuidv7()), :itService, :name, :category, :position, :initial)
                            ON CONFLICT (id) DO UPDATE
                            SET name = EXCLUDED.name, category = EXCLUDED.category,
                                position = EXCLUDED.position, initial = EXCLUDED.initial
                            RETURNING id
                            """)
                    .param("id", status.id() == null ? null : status.id().value(), Types.OTHER)
                    .param("itService", itService.value())
                    .param("name", status.name())
                    .param("category", status.category().name())
                    .param("position", position)
                    .param("initial", position == draft.initial())
                    .query(UUID.class)
                    .single());
        }
        saveApprovals(draft, ids);
        for (WorkflowDraft.TransitionDraft transition : draft.transitions()) {
            jdbc.sql("""
                            INSERT INTO workflow_transitions (service_id, from_status_id, to_status_id)
                            VALUES (:itService, :from, :to)
                            """)
                    .param("itService", itService.value())
                    .param("from", ids.get(transition.from()))
                    .param("to", ids.get(transition.to()))
                    .update();
        }
    }

    private void saveApprovals(WorkflowDraft draft, List<UUID> ids) {
        jdbc.sql("DELETE FROM workflow_status_approvers WHERE status_id = ANY(:ids)")
                .param("ids", ids.toArray(UUID[]::new))
                .update();
        for (int position = 0; position < draft.statuses().size(); position++) {
            WorkflowDraft.ApprovalDraft approval =
                    draft.statuses().get(position).approval();
            if (approval == null) {
                continue;
            }
            UUID status = ids.get(position);
            jdbc.sql("""
                            UPDATE workflow_statuses
                            SET approved_status_id = :approved, declined_status_id = :declined, approval_scope = :scope,
                                approvals_needed = :needed
                            WHERE id = :status
                            """)
                    .param("scope", approval.scope().name())
                    .param("needed", approval.needed())
                    .param("approved", ids.get(approval.approved()))
                    .param("declined", ids.get(approval.declined()))
                    .param("status", status)
                    .update();
            int added = jdbc.sql("""
                            INSERT INTO workflow_status_approvers (status_id, user_id)
                            SELECT :status, id FROM users WHERE email = ANY(:emails)
                            """)
                    .param("status", status)
                    .param(
                            "emails",
                            approval.approvers().stream()
                                    .map(EmailAddress::value)
                                    .toArray(String[]::new))
                    .update();
            if (added != approval.approvers().size()) {
                throw new InvalidInputException("an approver has no account");
            }
        }
    }
}
