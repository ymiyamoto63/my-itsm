package com.example.backend.platform.workflow.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

public record WorkflowDraft(List<StatusDraft> statuses, int initial, Set<TransitionDraft> transitions) {

    public static final int MAX_STATUSES = 20;

    public record StatusDraft(
            @Nullable StatusId id,
            String name,
            StatusCategory category,
            @Nullable ApprovalDraft approval) {

        public StatusDraft {
            name = Text.required(name, "status name", 40);
        }

        public StatusDraft(@Nullable StatusId id, String name, StatusCategory category) {
            this(id, name, category, null);
        }
    }

    public record ApprovalDraft(
            List<EmailAddress> approvers, int needed, int approved, int declined, ApprovalScope scope) {

        public static final int MAX_APPROVERS = 10;

        public ApprovalDraft {
            approvers = List.copyOf(approvers);
            if (approvers.isEmpty() || approvers.size() > MAX_APPROVERS) {
                throw new InvalidInputException("an approval has 1 to " + MAX_APPROVERS + " approvers");
            }
            if (Set.copyOf(approvers).size() != approvers.size()) {
                throw new InvalidInputException("an approver appears twice");
            }
            if (needed < 1 || needed > approvers.size()) {
                throw new InvalidInputException("an approval needs 1 to " + approvers.size() + " approvals");
            }
        }
    }

    public record TransitionDraft(int from, int to) {}

    public WorkflowDraft {
        statuses = List.copyOf(statuses);
        transitions = Set.copyOf(transitions);
        if (statuses.isEmpty() || statuses.size() > MAX_STATUSES) {
            throw new InvalidInputException("a workflow has 1 to " + MAX_STATUSES + " statuses");
        }
        Set<String> names = new HashSet<>();
        Set<StatusId> ids = new HashSet<>();
        for (StatusDraft status : statuses) {
            if (!names.add(status.name().toLowerCase(Locale.ROOT))) {
                throw new InvalidInputException("status " + status.name() + " appears twice");
            }
            if (status.id() != null && !ids.add(status.id())) {
                throw new InvalidInputException("a status appears twice");
            }
        }
        if (!isIndex(initial, statuses) || statuses.get(initial).category() != StatusCategory.WAITING_FOR_SUPPORT) {
            throw new InvalidInputException("the first status of a request must wait for support");
        }
        if (statuses.stream().noneMatch(status -> status.category() == StatusCategory.RESOLVED)) {
            throw new InvalidInputException("a workflow needs a resolved status");
        }
        for (int index = 0; index < statuses.size(); index++) {
            checkApproval(index, statuses);
        }
        for (TransitionDraft transition : transitions) {
            if (!isIndex(transition.from(), statuses)
                    || !isIndex(transition.to(), statuses)
                    || transition.from() == transition.to()) {
                throw new InvalidInputException("a transition must connect two different statuses");
            }
            if (statuses.get(transition.from()).category() == StatusCategory.CLOSED) {
                throw new InvalidInputException("a closed status cannot move anywhere");
            }
        }
        List<String> stuck = stuck(statuses, transitions);
        if (!stuck.isEmpty()) {
            throw new InvalidInputException(String.join(", ", stuck) + " cannot lead to a resolved status");
        }
    }

    public static WorkflowDraft standard() {
        List<StatusDraft> statuses = List.of(
                new StatusDraft(null, "サポート待ち", StatusCategory.WAITING_FOR_SUPPORT),
                new StatusDraft(null, "対応中", StatusCategory.IN_PROGRESS),
                new StatusDraft(null, "お客様の返信待ち", StatusCategory.WAITING_FOR_CUSTOMER),
                new StatusDraft(null, "解決済み", StatusCategory.RESOLVED),
                new StatusDraft(null, "完了", StatusCategory.CLOSED));
        Set<TransitionDraft> transitions = Set.of(
                new TransitionDraft(0, 1),
                new TransitionDraft(0, 2),
                new TransitionDraft(0, 3),
                new TransitionDraft(1, 0),
                new TransitionDraft(1, 2),
                new TransitionDraft(1, 3),
                new TransitionDraft(2, 1),
                new TransitionDraft(2, 3),
                new TransitionDraft(3, 4),
                new TransitionDraft(3, 0));
        return new WorkflowDraft(statuses, 0, transitions);
    }

    private static void checkApproval(int index, List<StatusDraft> statuses) {
        StatusDraft status = statuses.get(index);
        ApprovalDraft approval = status.approval();
        if (approval == null) {
            return;
        }
        if (status.category() == StatusCategory.CLOSED) {
            throw new InvalidInputException("a closed status cannot ask for approval");
        }
        for (int outcome : List.of(approval.approved(), approval.declined())) {
            if (!isIndex(outcome, statuses) || outcome == index) {
                throw new InvalidInputException("an approval must move the request to another status");
            }
        }
    }

    private static List<String> stuck(List<StatusDraft> statuses, Set<TransitionDraft> transitions) {
        List<TransitionDraft> moves = new ArrayList<>(transitions);
        for (int index = 0; index < statuses.size(); index++) {
            ApprovalDraft approval = statuses.get(index).approval();
            if (approval != null) {
                moves.add(new TransitionDraft(index, approval.approved()));
                moves.add(new TransitionDraft(index, approval.declined()));
            }
        }
        Set<Integer> resolvable = new HashSet<>();
        for (int index = 0; index < statuses.size(); index++) {
            if (!statuses.get(index).category().isOpen() && resolvable.add(index)) {
                reachBack(index, moves, resolvable);
            }
        }
        return IntStream.range(0, statuses.size())
                .filter(index -> !resolvable.contains(index))
                .mapToObj(index -> statuses.get(index).name())
                .toList();
    }

    private static void reachBack(int to, List<TransitionDraft> moves, Set<Integer> reached) {
        for (TransitionDraft move : moves) {
            if (move.to() == to && reached.add(move.from())) {
                reachBack(move.from(), moves, reached);
            }
        }
    }

    private static boolean isIndex(int index, List<StatusDraft> statuses) {
        return index >= 0 && index < statuses.size();
    }
}
