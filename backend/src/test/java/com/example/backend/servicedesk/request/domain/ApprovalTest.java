package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApprovalTest {

    private final User manager = customer("manager");
    private final User stranger = customer("stranger");

    @Test
    void approvalsAwaitOnlyTheirApprovers() {
        User colleague = customer("colleague");
        PendingApproval approval = new PendingApproval(
                List.of(Participant.of(manager), Participant.of(colleague)),
                List.of(Participant.of(colleague)),
                2,
                TestRequests.status(StatusCategory.IN_PROGRESS),
                TestRequests.status(StatusCategory.RESOLVED));

        assertThat(approval.awaits(manager)).isTrue();
        assertThat(approval.awaits(colleague)).isFalse();
        assertThat(approval.awaits(stranger)).isFalse();
        assertThat(approval.involves(colleague)).isTrue();
        assertThat(approval.involves(stranger)).isFalse();
    }

    @Test
    void approversSeeTheRequestTheyDecideOn() {
        ServiceRequest request = TestRequests.request(
                new RequestKey(new SupportDeskKey("IT"), 1),
                TestRequests.status(StatusCategory.WAITING_FOR_SUPPORT),
                Priority.MEDIUM,
                Participant.of(customer("reporter")),
                null,
                Instant.EPOCH);
        ServiceRequest awaiting = TestRequests.awaitingApprovalBy(request, Participant.of(manager));

        assertThat(awaiting.isVisibleTo(manager, Memberships.NONE)).isTrue();
        assertThat(awaiting.isVisibleTo(stranger, Memberships.NONE)).isFalse();
        assertThat(request.isVisibleTo(manager, Memberships.NONE)).isFalse();
    }

    @Test
    void enoughApprovalsOrASingleDeclineDecide() {
        WorkflowStatus approved = TestRequests.status(StatusCategory.IN_PROGRESS);
        WorkflowStatus declined = TestRequests.status(StatusCategory.RESOLVED);
        Participant first = Participant.of(manager);
        Participant second = Participant.of(stranger);

        PendingApproval none = new PendingApproval(List.of(first, second), List.of(), 2, approved, declined);
        assertThat(none.outcome(ApprovalDecision.APPROVED)).isEmpty();
        assertThat(none.outcome(ApprovalDecision.DECLINED)).contains(declined);

        PendingApproval one = new PendingApproval(List.of(first, second), List.of(first), 2, approved, declined);
        assertThat(one.outcome(ApprovalDecision.APPROVED)).contains(approved);
        assertThat(one.outcome(ApprovalDecision.DECLINED)).contains(declined);

        PendingApproval single = new PendingApproval(List.of(first), List.of(), 1, approved, declined);
        assertThat(single.outcome(ApprovalDecision.APPROVED)).contains(approved);
    }

    private static User customer(String name) {
        return new User(new UserId(UUID.randomUUID()), new EmailAddress(name + "@example.com"), name, Role.CUSTOMER);
    }
}
