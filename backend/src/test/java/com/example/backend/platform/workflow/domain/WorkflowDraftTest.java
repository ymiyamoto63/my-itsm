package com.example.backend.platform.workflow.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.workflow.domain.WorkflowDraft.ApprovalDraft;
import com.example.backend.platform.workflow.domain.WorkflowDraft.StatusDraft;
import com.example.backend.platform.workflow.domain.WorkflowDraft.TransitionDraft;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class WorkflowDraftTest {

    private static final StatusDraft WAITING = new StatusDraft(null, "受付", StatusCategory.WAITING_FOR_SUPPORT);
    private static final StatusDraft RESOLVED = new StatusDraft(null, "解決", StatusCategory.RESOLVED);
    private static final StatusDraft CLOSED = new StatusDraft(null, "完了", StatusCategory.CLOSED);

    @Test
    void acceptsAWorkflowThatStartsWaitingForSupportAndCanBeResolved() {
        WorkflowDraft draft = new WorkflowDraft(
                List.of(WAITING, RESOLVED, CLOSED), 0, Set.of(new TransitionDraft(0, 1), new TransitionDraft(1, 2)));

        assertThat(draft.statuses()).extracting(StatusDraft::name).containsExactly("受付", "解決", "完了");
    }

    @Test
    void theStandardWorkflowIsValid() {
        WorkflowDraft standard = WorkflowDraft.standard();

        assertThat(standard.statuses()).hasSize(5);
        assertThat(standard.transitions()).hasSize(10);
    }

    @Test
    void namesAreTrimmedRequiredAndShort() {
        assertThat(new StatusDraft(null, " 受付 ", StatusCategory.IN_PROGRESS).name())
                .isEqualTo("受付");
        assertInvalid(() -> new StatusDraft(null, " ", StatusCategory.IN_PROGRESS));
        assertThat(new StatusDraft(null, "あ".repeat(40), StatusCategory.IN_PROGRESS).name())
                .hasSize(40);
        assertInvalid(() -> new StatusDraft(null, "あ".repeat(41), StatusCategory.IN_PROGRESS));
    }

    @Test
    void holdsOneToTwentyStatuses() {
        assertInvalid(() -> new WorkflowDraft(List.of(), 0, Set.of()));
        assertThat(new WorkflowDraft(statuses(20), 0, Set.of()).statuses()).hasSize(20);
        assertInvalid(() -> new WorkflowDraft(statuses(21), 0, Set.of()));
    }

    @Test
    void statusesAppearOnce() {
        assertInvalid(() -> new WorkflowDraft(
                List.of(WAITING, RESOLVED, new StatusDraft(null, "解決", StatusCategory.CLOSED)), 0, Set.of()));
        assertInvalid(() -> new WorkflowDraft(
                List.of(WAITING, RESOLVED, new StatusDraft(null, "Done", StatusCategory.CLOSED), upper("Done")),
                0,
                Set.of()));
        StatusId id = new StatusId(UUID.randomUUID());
        assertInvalid(() -> new WorkflowDraft(
                List.of(
                        new StatusDraft(id, "受付", StatusCategory.WAITING_FOR_SUPPORT),
                        new StatusDraft(id, "解決", StatusCategory.RESOLVED)),
                0,
                Set.of()));
    }

    @Test
    void requestsStartInAStatusWaitingForSupport() {
        assertInvalid(() -> new WorkflowDraft(List.of(WAITING, RESOLVED), -1, Set.of()));
        assertInvalid(() -> new WorkflowDraft(List.of(WAITING, RESOLVED), 2, Set.of()));
        assertInvalid(() -> new WorkflowDraft(List.of(WAITING, RESOLVED), 1, Set.of()));
        assertThat(new WorkflowDraft(List.of(RESOLVED, WAITING), 1, Set.of()).initial())
                .isEqualTo(1);
    }

    @Test
    void needsAResolvedStatus() {
        assertInvalid(() -> new WorkflowDraft(List.of(WAITING, CLOSED), 0, Set.of()));
    }

    @Test
    void transitionsConnectTwoDifferentStatusesOfTheWorkflow() {
        List<StatusDraft> statuses = List.of(WAITING, RESOLVED, CLOSED);

        assertInvalid(() -> new WorkflowDraft(statuses, 0, Set.of(new TransitionDraft(-1, 1))));
        assertInvalid(() -> new WorkflowDraft(statuses, 0, Set.of(new TransitionDraft(3, 1))));
        assertInvalid(() -> new WorkflowDraft(statuses, 0, Set.of(new TransitionDraft(0, -1))));
        assertInvalid(() -> new WorkflowDraft(statuses, 0, Set.of(new TransitionDraft(0, 3))));
        assertInvalid(() -> new WorkflowDraft(statuses, 0, Set.of(new TransitionDraft(1, 1))));
        assertThat(new WorkflowDraft(statuses, 0, Set.of(new TransitionDraft(1, 2))).transitions())
                .containsExactly(new TransitionDraft(1, 2));
    }

    @Test
    void closedStatusesAreFinal() {
        assertInvalid(
                () -> new WorkflowDraft(List.of(WAITING, RESOLVED, CLOSED), 0, Set.of(new TransitionDraft(2, 1))));
    }

    @Test
    void anApprovalNamesItsApproversAndWhereTheRequestGoesNext() {
        StatusDraft asking = new StatusDraft(
                null,
                "承認待ち",
                StatusCategory.WAITING_FOR_SUPPORT,
                new ApprovalDraft(List.of(email("a")), 1, 1, 2, ApprovalScope.EVERY_REQUEST));

        assertThat(new WorkflowDraft(List.of(asking, RESOLVED, CLOSED), 0, Set.of())
                        .statuses()
                        .getFirst()
                        .approval())
                .isEqualTo(new ApprovalDraft(List.of(email("a")), 1, 1, 2, ApprovalScope.EVERY_REQUEST));
        assertInvalid(() -> new ApprovalDraft(List.of(), 1, 1, 2, ApprovalScope.EVERY_REQUEST));
        assertThat(new ApprovalDraft(emails(10), 1, 1, 2, ApprovalScope.EVERY_REQUEST).approvers())
                .hasSize(10);
        assertInvalid(() -> new ApprovalDraft(emails(11), 1, 1, 2, ApprovalScope.EVERY_REQUEST));
        assertInvalid(() -> new ApprovalDraft(List.of(email("a"), email("a")), 1, 1, 2, ApprovalScope.EVERY_REQUEST));
    }

    @Test
    void anApprovalNeedsAtLeastOneApprovalAndNoMoreThanItsApprovers() {
        assertThat(new ApprovalDraft(emails(10), 10, 1, 2, ApprovalScope.EVERY_REQUEST).needed())
                .isEqualTo(10);
        assertInvalid(() -> new ApprovalDraft(emails(3), 0, 1, 2, ApprovalScope.EVERY_REQUEST));
        assertInvalid(() -> new ApprovalDraft(emails(3), 4, 1, 2, ApprovalScope.EVERY_REQUEST));
    }

    @Test
    void anApprovalMovesTheRequestToAnotherStatusOfTheWorkflow() {
        for (int[] outcomes : new int[][] {{-1, 1}, {3, 1}, {1, -1}, {1, 3}, {0, 1}, {1, 0}}) {
            assertInvalid(() ->
                    new WorkflowDraft(List.of(asking(outcomes[0], outcomes[1]), RESOLVED, CLOSED), 0, Set.of()));
        }
        assertInvalid(() -> new WorkflowDraft(
                List.of(
                        WAITING,
                        RESOLVED,
                        new StatusDraft(
                                null,
                                "完了",
                                StatusCategory.CLOSED,
                                new ApprovalDraft(List.of(email("a")), 1, 0, 1, ApprovalScope.EVERY_REQUEST))),
                0,
                Set.of()));
    }

    private static StatusDraft asking(int approved, int declined) {
        return new StatusDraft(
                null,
                "承認待ち",
                StatusCategory.WAITING_FOR_SUPPORT,
                new ApprovalDraft(List.of(email("a")), 1, approved, declined, ApprovalScope.EVERY_REQUEST));
    }

    private static EmailAddress email(String name) {
        return new EmailAddress(name + "@example.com");
    }

    private static List<EmailAddress> emails(int count) {
        return IntStream.range(0, count)
                .mapToObj(index -> email("user" + index))
                .toList();
    }

    private static StatusDraft upper(String name) {
        return new StatusDraft(null, name.toUpperCase(java.util.Locale.ROOT), StatusCategory.IN_PROGRESS);
    }

    private static List<StatusDraft> statuses(int count) {
        List<StatusDraft> statuses = new ArrayList<>(List.of(WAITING, RESOLVED));
        IntStream.range(2, count)
                .forEach(index -> statuses.add(new StatusDraft(null, "状態 " + index, StatusCategory.IN_PROGRESS)));
        return statuses;
    }

    private static void assertInvalid(Runnable construction) {
        assertThatThrownBy(construction::run).isInstanceOf(InvalidInputException.class);
    }
}
