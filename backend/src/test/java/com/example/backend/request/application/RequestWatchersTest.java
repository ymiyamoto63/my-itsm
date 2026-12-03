package com.example.backend.request.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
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
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.domain.ServiceAccountId;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.workflow.domain.StatusCategory;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RequestWatchersTest {

    private static final User AGENT =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT);

    private static final TenantId HERE = new TenantId(UUID.randomUUID());
    private static final TenantId ELSEWHERE = new TenantId(UUID.randomUUID());

    private final ServiceAccountSelection serviceAccounts = mock(ServiceAccountSelection.class);
    private final Map<UserId, UserAccount> accounts = new HashMap<>();
    private final Users users = mock(Users.class);
    private final RequestWatchers watchers = new RequestWatchers(serviceAccounts, users);

    private CurrentTenant.@Nullable Scope tenant;
    private CurrentTenant.@Nullable Scope visibility;

    @BeforeEach
    void workHere() {
        when(serviceAccounts.canSee(any(), any())).thenReturn(true);
        when(users.findAccountById(any()))
                .thenAnswer(call -> Optional.ofNullable(accounts.get(call.<UserId>getArgument(0))));
        signUp(AGENT);
        tenant = CurrentTenant.enter(HERE);
        visibility =
                CurrentServiceAccounts.enter(Visibility.of(Set.of(TestRequests.SERVICE_ACCOUNT), Optional.empty()));
    }

    @AfterEach
    void leave() {
        Objects.requireNonNull(visibility).close();
        Objects.requireNonNull(tenant).close();
    }

    @Test
    void stopsNotifyingClientsThatHaveGone() {
        List<RequestKey> heard = new ArrayList<>();
        List<RequestKey> attemptsToGone = new ArrayList<>();
        List<RequestKey> attemptsToClosed = new ArrayList<>();
        watchers.add(AGENT, List.of(), Set.of(), heard::add);
        watchers.add(AGENT, List.of(), Set.of(), key -> {
            attemptsToGone.add(key);
            throw new IOException("client went away");
        });
        watchers.add(AGENT, List.of(), Set.of(), key -> {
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
    void agentsDoNotHearAboutProjectsTheyDoNotHandle() {
        List<RequestKey> handling = new ArrayList<>();
        List<RequestKey> outside = new ArrayList<>();
        watchers.add(AGENT, List.of(), Set.of(), handling::add);
        watchers.add(AGENT, List.of(), Set.of(new ProjectKey("IT")), outside::add);

        watchers.submitted(new RequestSubmitted(request(4)));

        assertThat(handling).containsExactly(key(4));
        assertThat(outside).isEmpty();
    }

    @Test
    void nobodyHearsAboutRequestsOfAnotherTenant() {
        List<RequestKey> heardHere = new ArrayList<>();
        List<RequestKey> heardElsewhere = new ArrayList<>();
        watchers.add(AGENT, List.of(), Set.of(), heardHere::add);
        try (var _ = CurrentTenant.enter(ELSEWHERE)) {
            watchers.add(AGENT, List.of(), Set.of(), heardElsewhere::add);
        }

        watchers.submitted(new RequestSubmitted(request(5)));
        watchers.approvalRequested(new ApprovalRequested(request(6), List.of(Participant.of(AGENT))));

        assertThat(heardHere).containsExactly(key(5), key(6));
        assertThat(heardElsewhere).isEmpty();
    }

    @Test
    void nobodyHearsAboutRequestsOfAServiceAccountTheyDoNotSee() {
        List<RequestKey> heardInside = new ArrayList<>();
        List<RequestKey> heardOutside = new ArrayList<>();
        List<RequestKey> heardEverywhere = new ArrayList<>();
        watchers.add(AGENT, List.of(), Set.of(), heardInside::add);
        try (var _ = CurrentServiceAccounts.enter(
                Visibility.of(Set.of(new ServiceAccountId(UUID.randomUUID())), Optional.empty()))) {
            watchers.add(AGENT, List.of(), Set.of(), heardOutside::add);
        }
        try (var _ = CurrentServiceAccounts.enter(Visibility.everything(Optional.empty()))) {
            watchers.add(AGENT, List.of(), Set.of(), heardEverywhere::add);
        }

        watchers.submitted(new RequestSubmitted(request(7)));
        watchers.approvalRequested(new ApprovalRequested(request(8), List.of(Participant.of(AGENT))));

        assertThat(heardInside).containsExactly(key(7), key(8));
        assertThat(heardEverywhere).containsExactly(key(7), key(8));
        assertThat(heardOutside).isEmpty();
    }

    @Test
    void watchersWhoLeftTheServiceAccountHearNoMore() {
        List<RequestKey> heard = new ArrayList<>();
        watchers.add(AGENT, List.of(), Set.of(), heard::add);
        when(serviceAccounts.canSee(AGENT, TestRequests.SERVICE_ACCOUNT)).thenReturn(false);

        watchers.submitted(new RequestSubmitted(request(9)));
        watchers.approvalRequested(new ApprovalRequested(request(10), List.of(Participant.of(AGENT))));

        assertThat(heard).isEmpty();
    }

    @Test
    void approversHearTheyAreAskedToDecide() {
        User manager =
                new User(new UserId(UUID.randomUUID()), new EmailAddress("manager@example.com"), "部長", Role.CUSTOMER);
        List<RequestKey> managerHeard = new ArrayList<>();
        List<RequestKey> agentHeard = new ArrayList<>();
        signUp(manager);
        watchers.add(manager, List.of(), Set.of(), managerHeard::add);
        watchers.add(AGENT, List.of(), Set.of(), agentHeard::add);

        watchers.approvalRequested(new ApprovalRequested(request(3), List.of(Participant.of(manager))));

        assertThat(managerHeard).containsExactly(key(3));
        assertThat(agentHeard).isEmpty();
    }

    @Test
    void watchersWhoWereDeactivatedOrGotAnotherRoleHearNoMore() {
        User other =
                new User(new UserId(UUID.randomUUID()), new EmailAddress("other@example.com"), "別の担当者", Role.AGENT);
        signUp(other);
        List<RequestKey> agentHeard = new ArrayList<>();
        List<RequestKey> otherHeard = new ArrayList<>();
        watchers.add(AGENT, List.of(), Set.of(), agentHeard::add);
        watchers.add(other, List.of(), Set.of(), otherHeard::add);
        accounts.put(AGENT.id(), new UserAccount(AGENT, "{noop}secret", true));
        accounts.put(
                other.id(),
                new UserAccount(
                        new User(other.id(), other.email(), other.displayName(), Role.CUSTOMER),
                        "{noop}secret",
                        false));

        watchers.submitted(new RequestSubmitted(request(11)));
        accounts.put(AGENT.id(), new UserAccount(AGENT, "{noop}secret", false));
        watchers.submitted(new RequestSubmitted(request(12)));

        assertThat(agentHeard).isEmpty();
        assertThat(otherHeard).isEmpty();
    }

    private void signUp(User user) {
        accounts.put(user.id(), new UserAccount(user, "{noop}secret", false));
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
