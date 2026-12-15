package com.example.backend.servicedesk.request.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.TestRequests;
import com.example.backend.shared.domain.ConflictException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RequestDeskTest {

    private final ServiceRequests requests = mock();
    private final RequestActivities activities = mock();
    private final RequestLocks locks = mock();
    private final RequestHistory history = new RequestHistory(activities, mock());
    private final RequestDesk desk = new RequestDesk(
            requests,
            new RequestChanges(
                    requests,
                    locks,
                    history,
                    new StatusChanges(requests, locks, history, mock(), mock()),
                    mock(),
                    mock(),
                    mock(),
                    List.of()),
            mock(),
            mock(),
            mock(),
            mock());

    @Test
    @Requirement(id = "R69-0-12")
    void statusChangedBySomeoneElseInTheMeantimeIsAConflict() {
        User agent = new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT);
        RequestKey key = new RequestKey(new ItServiceKey("IT"), 1);
        WorkflowStatus waiting = TestRequests.status(StatusCategory.WAITING_FOR_SUPPORT);
        WorkflowStatus inProgress = TestRequests.status(StatusCategory.IN_PROGRESS);
        ServiceRequest request = new ServiceRequest(
                new RequestId(UUID.randomUUID()),
                key,
                null,
                "相談",
                WorkCategory.SERVICE_REQUEST,
                new RequestContent("PC が動かない", "", List.of()),
                waiting,
                List.of(inProgress),
                Priority.MEDIUM,
                new Participant(new UserId(UUID.randomUUID()), "アリス"),
                List.of(),
                null,
                null,
                null,
                List.of(),
                null,
                Labels.of(List.of()),
                Instant.EPOCH,
                Instant.EPOCH,
                null);
        when(requests.findByKey(key)).thenReturn(Optional.of(request));
        when(locks.lock(key)).thenReturn(request);
        when(requests.changeStatus(request.id(), waiting.id(), inProgress.id())).thenReturn(false);

        assertThatThrownBy(() -> desk.changeStatus(agent, key, inProgress.id())).isInstanceOf(ConflictException.class);
        verify(activities, never()).record(any(), any(), any());
    }
}
