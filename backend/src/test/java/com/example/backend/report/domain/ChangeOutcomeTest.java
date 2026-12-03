package com.example.backend.report.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.change.domain.ChangeResult;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.TestRequests;
import com.example.backend.workflow.domain.StatusCategory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChangeOutcomeTest {

    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");

    @Test
    void changesAreCountedByTheResultOfTheirReview() {
        ServiceRequest succeeded = request(1, WorkCategory.CHANGE);
        ServiceRequest partly = request(2, WorkCategory.CHANGE);
        ServiceRequest failed = request(3, WorkCategory.CHANGE);
        ServiceRequest notReviewed = request(4, WorkCategory.CHANGE);
        ServiceRequest incident = request(5, WorkCategory.INCIDENT);

        ChangeOutcome outcome = ChangeOutcome.of(
                List.of(succeeded, partly, failed, notReviewed, incident),
                Map.of(
                        succeeded.id(), ChangeResult.SUCCESS,
                        partly.id(), ChangeResult.PARTIAL,
                        failed.id(), ChangeResult.FAILED,
                        incident.id(), ChangeResult.SUCCESS));

        assertThat(outcome).isEqualTo(new ChangeOutcome(4, 1, 1, 1));
    }

    private static ServiceRequest request(int number, WorkCategory category) {
        return TestRequests.request(
                new RequestKey(new ProjectKey("IT"), number),
                TestRequests.status(StatusCategory.RESOLVED),
                Priority.MEDIUM,
                REPORTER,
                null,
                Instant.EPOCH,
                category);
    }
}
