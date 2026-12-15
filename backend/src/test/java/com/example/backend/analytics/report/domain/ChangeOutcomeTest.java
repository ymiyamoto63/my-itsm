package com.example.backend.analytics.report.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.TestRequests;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChangeOutcomeTest {

    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");

    @Test
    @Requirement(id = "R69-0-292")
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
                new RequestKey(new ItServiceKey("IT"), number),
                TestRequests.status(StatusCategory.RESOLVED),
                Priority.MEDIUM,
                REPORTER,
                null,
                Instant.EPOCH,
                category);
    }
}
