package com.example.backend.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.workflow.domain.StatusCategory;
import com.example.backend.workflow.domain.WorkflowStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApprovalTest {

    private final User manager = customer("manager");
    private final User stranger = customer("stranger");

    @Test
    void approvalsAwaitOnlyTheirApprovers() {
        PendingApproval approval = new PendingApproval(
                List.of(Participant.of(manager)),
                TestRequests.status(StatusCategory.IN_PROGRESS),
                TestRequests.status(StatusCategory.RESOLVED));

        assertThat(approval.awaits(manager)).isTrue();
        assertThat(approval.awaits(stranger)).isFalse();
    }

    @Test
    void approversSeeTheRequestTheyDecideOn() {
        ServiceRequest request = TestRequests.request(
                new RequestKey(new ProjectKey("IT"), 1),
                TestRequests.status(StatusCategory.WAITING_FOR_SUPPORT),
                Priority.MEDIUM,
                Participant.of(customer("reporter")),
                null,
                Instant.EPOCH);
        ServiceRequest awaiting = TestRequests.awaitingApprovalBy(request, Participant.of(manager));

        assertThat(awaiting.isVisibleTo(manager, List.of())).isTrue();
        assertThat(awaiting.isVisibleTo(stranger, List.of())).isFalse();
        assertThat(request.isVisibleTo(manager, List.of())).isFalse();
    }

    @Test
    void eachDecisionLeadsToItsOwnStatus() {
        WorkflowStatus approved = TestRequests.status(StatusCategory.IN_PROGRESS);
        WorkflowStatus declined = TestRequests.status(StatusCategory.RESOLVED);
        PendingApproval approval = new PendingApproval(List.of(), approved, declined);

        assertThat(approval.outcome(ApprovalDecision.APPROVED)).isEqualTo(approved);
        assertThat(approval.outcome(ApprovalDecision.DECLINED)).isEqualTo(declined);
    }

    private static User customer(String name) {
        return new User(new UserId(UUID.randomUUID()), new EmailAddress(name + "@example.com"), name, Role.CUSTOMER);
    }
}
