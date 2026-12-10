package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.servicedesk.request.domain.ActivityRecorded;
import com.example.backend.servicedesk.request.domain.ApprovalRequested;
import com.example.backend.servicedesk.request.domain.ReplyApprovalRequested;
import com.example.backend.servicedesk.request.domain.ReplyDeclined;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class RequestWatchers {

    private final Set<Watcher> watchers = ConcurrentHashMap.newKeySet();
    private final Users users;

    RequestWatchers(Users users) {
        this.users = users;
    }

    void add(User viewer, Memberships memberships, Set<ItServiceKey> closedItServices, RequestChangeListener listener) {
        watchers.add(new Watcher(viewer, memberships, closedItServices, listener));
    }

    @TransactionalEventListener
    void submitted(RequestSubmitted event) {
        notifyWatchers(event.request(), viewer -> true);
    }

    @TransactionalEventListener
    void recorded(ActivityRecorded event) {
        notifyWatchers(event.request(), event.activity()::isVisibleTo);
    }

    @TransactionalEventListener
    void approvalRequested(ApprovalRequested event) {
        for (Watcher watcher : currentWatchers()) {
            if (event.approvers().stream().anyMatch(approver -> approver.id().equals(watcher.viewer.id()))) {
                deliver(watcher, event.request());
            }
        }
    }

    @TransactionalEventListener
    void replyApprovalRequested(ReplyApprovalRequested event) {
        notifyWatchers(event.request(), viewer -> viewer.role().isStaff());
    }

    @TransactionalEventListener
    void replyDeclined(ReplyDeclined event) {
        notifyWatchers(event.request(), viewer -> viewer.role().isStaff());
    }

    private void notifyWatchers(ServiceRequest request, Predicate<User> seesChange) {
        for (Watcher watcher : currentWatchers()) {
            if (request.isVisibleTo(watcher.viewer, watcher.memberships)
                    && !watcher.closedItServices.contains(request.key().itService())
                    && seesChange.test(watcher.viewer)) {
                deliver(watcher, request);
            }
        }
    }

    private List<Watcher> currentWatchers() {
        List<Watcher> all = List.copyOf(watchers);
        List<Watcher> stale =
                all.stream().filter(watcher -> !isStillTheSame(watcher.viewer)).toList();
        stale.forEach(watchers::remove);
        return all.stream().filter(watcher -> !stale.contains(watcher)).toList();
    }

    private boolean isStillTheSame(User viewer) {
        return users.findAccountById(viewer.id())
                .filter(account -> account.status() == AccountStatus.ACTIVE)
                .filter(account -> account.user().role() == viewer.role())
                .isPresent();
    }

    private void deliver(Watcher watcher, ServiceRequest request) {
        try {
            watcher.listener.changed(request.key());
        } catch (IOException | IllegalStateException disconnected) {
            watchers.remove(watcher);
        }
    }

    private static final class Watcher {

        private final User viewer;
        private final Memberships memberships;
        private final Set<ItServiceKey> closedItServices;
        private final RequestChangeListener listener;

        private Watcher(
                User viewer,
                Memberships memberships,
                Set<ItServiceKey> closedItServices,
                RequestChangeListener listener) {
            this.viewer = viewer;
            this.memberships = memberships;
            this.closedItServices = closedItServices;
            this.listener = listener;
        }
    }
}
