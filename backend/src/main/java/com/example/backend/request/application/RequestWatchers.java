package com.example.backend.request.application;

import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.AccountStatus;
import com.example.backend.identity.domain.User;
import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.ActivityRecorded;
import com.example.backend.request.domain.ApprovalRequested;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.domain.TenantId;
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
    private final ServiceAccountSelection serviceAccounts;
    private final Users users;

    RequestWatchers(ServiceAccountSelection serviceAccounts, Users users) {
        this.serviceAccounts = serviceAccounts;
        this.users = users;
    }

    void add(
            User viewer,
            List<OrganizationId> organizations,
            Set<ProjectKey> closedProjects,
            RequestChangeListener listener) {
        watchers.add(new Watcher(
                CurrentTenant.require(),
                CurrentServiceAccounts.get().orElseThrow(),
                viewer,
                organizations,
                closedProjects,
                listener));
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
        for (Watcher watcher : watchersInThisTenant()) {
            if (seesServiceAccountOf(watcher, event.request())
                    && event.approvers().stream()
                            .anyMatch(approver -> approver.id().equals(watcher.viewer.id()))) {
                deliver(watcher, event.request());
            }
        }
    }

    private void notifyWatchers(ServiceRequest request, Predicate<User> seesChange) {
        for (Watcher watcher : watchersInThisTenant()) {
            if (seesServiceAccountOf(watcher, request)
                    && request.isVisibleTo(watcher.viewer, watcher.organizations)
                    && !watcher.closedProjects.contains(request.key().project())
                    && seesChange.test(watcher.viewer)) {
                deliver(watcher, request);
            }
        }
    }

    private boolean seesServiceAccountOf(Watcher watcher, ServiceRequest request) {
        return watcher.visibility.shows(request.serviceAccount())
                && serviceAccounts.canSee(watcher.viewer, request.serviceAccount());
    }

    private List<Watcher> watchersInThisTenant() {
        TenantId tenant = CurrentTenant.require();
        List<Watcher> here = watchers.stream()
                .filter(watcher -> watcher.tenant.equals(tenant))
                .toList();
        List<Watcher> stale =
                here.stream().filter(watcher -> !isStillTheSame(watcher.viewer)).toList();
        stale.forEach(watchers::remove);
        return here.stream().filter(watcher -> !stale.contains(watcher)).toList();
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

        private final TenantId tenant;
        private final Visibility visibility;
        private final User viewer;
        private final List<OrganizationId> organizations;
        private final Set<ProjectKey> closedProjects;
        private final RequestChangeListener listener;

        private Watcher(
                TenantId tenant,
                Visibility visibility,
                User viewer,
                List<OrganizationId> organizations,
                Set<ProjectKey> closedProjects,
                RequestChangeListener listener) {
            this.tenant = tenant;
            this.visibility = visibility;
            this.viewer = viewer;
            this.organizations = organizations;
            this.closedProjects = closedProjects;
            this.listener = listener;
        }
    }
}
