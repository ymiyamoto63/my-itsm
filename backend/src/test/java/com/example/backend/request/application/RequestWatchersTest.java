package com.example.backend.request.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.ApprovalRequested;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.TestRequests;
import com.example.backend.workflow.domain.StatusCategory;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RequestWatchersTest {

    private static final User AGENT =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT);

    private final RequestWatchers watchers = new RequestWatchers();

    @Test
    void stopsNotifyingClientsThatHaveGone() {
        List<RequestKey> heard = new ArrayList<>();
        List<RequestKey> attemptsToGone = new ArrayList<>();
        List<RequestKey> attemptsToClosed = new ArrayList<>();
        watchers.add(AGENT, List.of(), heard::add);
        watchers.add(AGENT, List.of(), key -> {
            attemptsToGone.add(key);
            throw new IOException("client went away");
        });
        watchers.add(AGENT, List.of(), key -> {
            attemptsToClosed.add(key);
            throw new IllegalStateException("stream already closed");
        });

        watchers.submitted(new RequestSubmitted(request(1)));
        watchers.submitted(new RequestSubmitted(request(2)));

        assertThat(heard).containsExactly(key(1), key(2));
        assertThat(attemptsToGone).containsExactly(key(1));
        assertThat(attemptsToClosed).containsExactly(key(1));
    }

    @Test
    void approversHearTheyAreAskedToDecide() {
        User manager =
                new User(new UserId(UUID.randomUUID()), new EmailAddress("manager@example.com"), "部長", Role.CUSTOMER);
        List<RequestKey> managerHeard = new ArrayList<>();
        List<RequestKey> agentHeard = new ArrayList<>();
        watchers.add(manager, List.of(), managerHeard::add);
        watchers.add(AGENT, List.of(), agentHeard::add);

        watchers.approvalRequested(new ApprovalRequested(request(3), List.of(Participant.of(manager))));

        assertThat(managerHeard).containsExactly(key(3));
        assertThat(agentHeard).isEmpty();
    }

    private static RequestKey key(int number) {
        return new RequestKey(new ProjectKey("IT"), number);
    }

    private static ServiceRequest request(int number) {
        return TestRequests.request(
                key(number),
                TestRequests.status(StatusCategory.WAITING_FOR_SUPPORT),
                Priority.MEDIUM,
                new Participant(new UserId(UUID.randomUUID()), "アリス"),
                null,
                Instant.EPOCH);
    }
}
