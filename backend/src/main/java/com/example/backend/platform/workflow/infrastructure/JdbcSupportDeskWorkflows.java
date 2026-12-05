package com.example.backend.platform.workflow.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.application.SupportDeskWorkflows;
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
class JdbcSupportDeskWorkflows implements SupportDeskWorkflows {

    private final JdbcClient jdbc;

    JdbcSupportDeskWorkflows(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record StatusRow(WorkflowStatus status, boolean initial) {}

    @Override
    public Workflow find(SupportDeskKey supportDesk) {
        List<StatusRow> rows = jdbc.sql("""
                        SELECT s.id, s.name, s.category, s.initial
                        FROM workflow_statuses s
                        JOIN support_desks p ON p.id = s.support_desk_id
                        WHERE p.key = :supportDesk
                        ORDER BY s.position
                        """)
                .param("supportDesk", supportDesk.value())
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
                        JOIN support_desks p ON p.id = t.support_desk_id
                        WHERE p.key = :supportDesk
                        """)
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> new Workflow.Transition(
                        new StatusId(rs.getObject("from_status_id", UUID.class)),
                        new StatusId(rs.getObject("to_status_id", UUID.class))))
                .list());
        StatusId initial = rows.stream()
                .filter(StatusRow::initial)
                .map(row -> row.status().id())
                .findFirst()
                .orElseThrow();
        return new Workflow(
                rows.stream().map(StatusRow::status).toList(), initial, transitions, approvals(supportDesk));
    }

    private record ApproverRow(
            StatusId status,
            int needed,
            StatusId approved,
            StatusId declined,
            ApprovalScope scope,
            Approver approver) {}

    private Map<StatusId, ApprovalStep> approvals(SupportDeskKey supportDesk) {
        List<ApproverRow> rows = jdbc.sql("""
                        SELECT s.id, s.approvals_needed, s.approved_status_id, s.declined_status_id, s.approval_scope,
                               u.id AS user_id, u.display_name, u.email
                        FROM workflow_statuses s
                        JOIN support_desks p ON p.id = s.support_desk_id
                        JOIN workflow_status_approvers a ON a.status_id = s.id
                        JOIN users u ON u.id = a.user_id
                        WHERE p.key = :supportDesk AND s.approved_status_id IS NOT NULL
                        ORDER BY u.display_name, u.id
                        """)
                .param("supportDesk", supportDesk.value())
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
    public void save(SupportDeskId supportDesk, WorkflowDraft draft) {
        List<UUID> kept = draft.statuses().stream()
                .filter(status -> status.id() != null)
                .map(status -> status.id().value())
                .toList();
        int known = jdbc.sql(
                        "SELECT count(*) FROM workflow_statuses WHERE support_desk_id = :supportDesk AND id = ANY(:kept)")
                .param("supportDesk", supportDesk.value())
                .param("kept", kept.toArray(UUID[]::new))
                .query(Integer.class)
                .single();
        if (known != kept.size()) {
            throw new InvalidInputException("a status belongs to another workflow");
        }
        jdbc.sql("DELETE FROM workflow_transitions WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .update();
        jdbc.sql("""
                        UPDATE workflow_statuses
                        SET initial = false, name = id::text, approved_status_id = NULL, declined_status_id = NULL,
                            approval_scope = 'EVERY_REQUEST', approvals_needed = 1
                        WHERE support_desk_id = :supportDesk
                        """).param("supportDesk", supportDesk.value()).update();
        try {
            jdbc.sql("DELETE FROM workflow_statuses WHERE support_desk_id = :supportDesk AND NOT id = ANY(:kept)")
                    .param("supportDesk", supportDesk.value())
                    .param("kept", kept.toArray(UUID[]::new))
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("a status that requests are in cannot be removed");
        }
        List<UUID> ids = new ArrayList<>();
        for (int position = 0; position < draft.statuses().size(); position++) {
            WorkflowDraft.StatusDraft status = draft.statuses().get(position);
            ids.add(jdbc.sql("""
                            INSERT INTO workflow_statuses (id, support_desk_id, name, category, position, initial)
                            VALUES (COALESCE(:id, uuidv7()), :supportDesk, :name, :category, :position, :initial)
                            ON CONFLICT (id) DO UPDATE
                            SET name = EXCLUDED.name, category = EXCLUDED.category,
                                position = EXCLUDED.position, initial = EXCLUDED.initial
                            RETURNING id
                            """)
                    .param("id", status.id() == null ? null : status.id().value(), Types.OTHER)
                    .param("supportDesk", supportDesk.value())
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
                            INSERT INTO workflow_transitions (support_desk_id, from_status_id, to_status_id)
                            VALUES (:supportDesk, :from, :to)
                            """)
                    .param("supportDesk", supportDesk.value())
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
