package com.example.backend.request.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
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

    private static RequestKey key(int number) {
        return new RequestKey(new ProjectKey("IT"), number);
    }

    private static ServiceRequest request(int number) {
        return new ServiceRequest(
                new RequestId(UUID.randomUUID()),
                key(number),
                "相談",
                new RequestContent("PC が動かない", "", List.of()),
                RequestStatus.WAITING_FOR_SUPPORT,
                Priority.MEDIUM,
                new Participant(new UserId(UUID.randomUUID()), "アリス"),
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }
}
