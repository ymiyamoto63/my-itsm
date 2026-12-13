package com.example.backend.servicedesk.request.application;

import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.NotFoundException;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class RequestLocks {

    private static final class Held {

        private final Set<RequestId> ids = new HashSet<>();
    }

    private final ServiceRequests requests;

    RequestLocks(ServiceRequests requests) {
        this.requests = requests;
    }

    public ServiceRequest lock(RequestKey key) {
        RequestId id = requests.findByKey(key)
                .orElseThrow(() -> new NotFoundException("no request " + key.value()))
                .id();
        lock(Set.of(id));
        return requests.findById(id).orElseThrow();
    }

    public void lock(Set<RequestId> ids) {
        Held held = held();
        requests.lock(ids);
        held.ids.addAll(ids);
    }

    public void requireHeld(RequestId id) {
        if (!held().ids.contains(id)) {
            throw new IllegalStateException(
                    "lock request " + id.value() + " with RequestLocks before changing what depends on other rows");
        }
    }

    private Held held() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("a request is locked only inside a read-write transaction");
        }
        if (TransactionSynchronizationManager.getResource(this) instanceof Held held) {
            return held;
        }
        Held held = new Held();
        TransactionSynchronizationManager.bindResource(this, held);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                TransactionSynchronizationManager.unbindResource(RequestLocks.this);
            }
        });
        return held;
    }
}
