package com.example.backend.servicedesk.request.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ApprovalRequested;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.ReplyApprovalRequested;
import com.example.backend.servicedesk.request.domain.ReplyDeclined;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.TestRequests;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RequestWatchersTest {

    private static final User AGENT =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT);

    private final Map<UserId, UserAccount> accounts = new HashMap<>();
    private final Users users = mock(Users.class);
    private final RequestWatchers watchers = new RequestWatchers(users);

    @BeforeEach
    void workHere() {
        when(users.findAccountById(any()))
                .thenAnswer(call -> Optional.ofNullable(accounts.get(call.<UserId>getArgument(0))));
        signUp(AGENT);
    }

    @Test
    void stopsNotifyingClientsThatHaveGone() {
        List<RequestKey> heard = new ArrayList<>();
        List<RequestKey> attemptsToGone = new ArrayList<>();
        List<RequestKey> attemptsToClosed = new ArrayList<>();
        watchers.add(AGENT, Memberships.NONE, Set.of(), heard::add);
        watchers.add(AGENT, Memberships.NONE, Set.of(), key -> {
            attemptsToGone.add(key);
            throw new IOException("client went away");
        });
        watchers.add(AGENT, Memberships.NONE, Set.of(), key -> {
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
    @Requirement(id = "R69-0-34")
    void agentsDoNotHearAboutItServicesTheyDoNotHandle() {
        List<RequestKey> handling = new ArrayList<>();
        List<RequestKey> outside = new ArrayList<>();
        watchers.add(AGENT, Memberships.NONE, Set.of(), handling::add);
        watchers.add(AGENT, Memberships.NONE, Set.of(new ItServiceKey("IT")), outside::add);

        watchers.submitted(new RequestSubmitted(request(4)));

        assertThat(handling).containsExactly(key(4));
        assertThat(outside).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-31")
    void approversHearTheyAreAskedToDecide() {
        User manager =
                new User(new UserId(UUID.randomUUID()), new EmailAddress("manager@example.com"), "部長", Role.CUSTOMER);
        List<RequestKey> managerHeard = new ArrayList<>();
        List<RequestKey> agentHeard = new ArrayList<>();
        signUp(manager);
        watchers.add(manager, Memberships.NONE, Set.of(), managerHeard::add);
        watchers.add(AGENT, Memberships.NONE, Set.of(), agentHeard::add);

        watchers.approvalRequested(new ApprovalRequested(request(3), List.of(Participant.of(manager))));

        assertThat(managerHeard).containsExactly(key(3));
        assertThat(agentHeard).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-35", value = "止められたアカウントや、ロールが変わった人の画面には、依頼の変化を知らせない")
    void watchersWhoWereDeactivatedOrGotAnotherRoleHearNoMore() {
        User other =
                new User(new UserId(UUID.randomUUID()), new EmailAddress("other@example.com"), "別の担当者", Role.AGENT);
        signUp(other);
        List<RequestKey> agentHeard = new ArrayList<>();
        List<RequestKey> otherHeard = new ArrayList<>();
        watchers.add(AGENT, Memberships.NONE, Set.of(), agentHeard::add);
        watchers.add(other, Memberships.NONE, Set.of(), otherHeard::add);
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

    @Test
    @Requirement(id = "R69-0-34")
    void onlyStaffHearAboutRepliesHeldForApprovalOrDeclined() {
        User reporter =
                new User(new UserId(UUID.randomUUID()), new EmailAddress("reporter@example.com"), "報告者", Role.CUSTOMER);
        signUp(reporter);
        List<RequestKey> reporterHeard = new ArrayList<>();
        List<RequestKey> agentHeard = new ArrayList<>();
        watchers.add(reporter, Memberships.NONE, Set.of(), reporterHeard::add);
        watchers.add(AGENT, Memberships.NONE, Set.of(), agentHeard::add);
        ServiceRequest request = TestRequests.request(
                key(21),
                TestRequests.status(StatusCategory.IN_PROGRESS),
                Priority.MEDIUM,
                Participant.of(reporter),
                null,
                Instant.EPOCH);
        Activity reply = new Activity(
                new ActivityId(UUID.randomUUID()),
                new Actor.Person(Participant.of(AGENT), true),
                new ActivityChange.Commented("返信", false),
                Instant.EPOCH);

        watchers.replyApprovalRequested(new ReplyApprovalRequested(request, reply, List.of()));
        watchers.replyDeclined(new ReplyDeclined(request, reply));

        assertThat(agentHeard).containsExactly(key(21), key(21));
        assertThat(reporterHeard).isEmpty();
    }

    private void signUp(User user) {
        accounts.put(user.id(), new UserAccount(user, "{noop}secret", false));
    }

    private static RequestKey key(int number) {
        return new RequestKey(new ItServiceKey("IT"), number);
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
