package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.ActivityRecorded;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class RequestWatchers {

    private final Set<Watcher> watchers = ConcurrentHashMap.newKeySet();

    void add(User viewer, RequestChangeListener listener) {
        watchers.add(new Watcher(viewer, listener));
    }

    @TransactionalEventListener
    void submitted(RequestSubmitted event) {
        notifyWatchers(event.request(), viewer -> true);
    }

    @TransactionalEventListener
    void recorded(ActivityRecorded event) {
        notifyWatchers(event.request(), event.activity()::isVisibleTo);
    }

    private void notifyWatchers(ServiceRequest request, Predicate<User> seesChange) {
        for (Watcher watcher : watchers) {
            if (request.isVisibleTo(watcher.viewer) && seesChange.test(watcher.viewer)) {
                deliver(watcher, request);
            }
        }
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
        private final RequestChangeListener listener;

        private Watcher(User viewer, RequestChangeListener listener) {
            this.viewer = viewer;
            this.listener = listener;
        }
    }
}
