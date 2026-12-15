package com.example.backend.servicedesk.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.ApiTest;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.application.RequestLocks;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.application.StatusChanges;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class RequestLocksTest extends ApiTest {

    private static final Actor RULE = new Actor.Rule("ロックの確認");

    @Autowired
    private RequestLocks locks;

    @Autowired
    private StatusChanges statusChanges;

    @Autowired
    private ServiceRequests requests;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private RequestKey key = new RequestKey(new ItServiceKey("XX"), 1);

    @BeforeEach
    void setUp() {
        RequestPostProcessor admin = signedIn("locks.admin@example.com", "管理者", "ADMIN");
        RequestPostProcessor customer = signedIn("locks.customer@example.com", "お客様", "CUSTOMER");
        String itService = uniqueItServiceKey();
        assertThat(post("/api/services", Map.of("key", itService, "name", "ロック", "description", ""), admin))
                .hasStatus(HttpStatus.CREATED);
        String type = read(
                post(
                        "/api/services/" + itService + "/request-types",
                        Map.of("name", "相談", "description", "", "workCategory", "SERVICE_REQUEST", "fields", List.of()),
                        admin),
                "$.id");
        key = RequestKey.parse(read(
                post(
                        "/api/services/" + itService + "/requests",
                        Map.of("requestTypeId", type, "summary", "PC が遅い", "details", "", "answers", Map.of()),
                        customer),
                "$.key"));
    }

    @Test
    void aStatusChangeOnARequestThatTheTransactionDidNotLockIsRefused() {
        inATransaction(() -> {
            WorkflowStatus next = inProgress(unlocked());
            assertThatThrownBy(() -> statusChanges.move(unlocked(), RULE, next))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("RequestLocks");
            statusChanges.move(locks.lock(key), RULE, next);
        });

        inATransaction(() -> {
            ServiceRequest request = unlocked();
            assertThat(request.status().category()).isEqualTo(StatusCategory.IN_PROGRESS);
            assertThatThrownBy(() -> locks.requireHeld(request.id())).isInstanceOf(IllegalStateException.class);
        });
    }

    @Test
    void aRequestIsLockedOnlyInsideAReadWriteTransaction() {
        assertThatThrownBy(() -> locks.lock(key)).isInstanceOf(IllegalStateException.class);

        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        readOnly.executeWithoutResult(
                status -> assertThatThrownBy(() -> locks.lock(key)).isInstanceOf(IllegalStateException.class));
    }

    @Test
    void lockingAMissingRequestIsNotFound() {
        RequestKey missing = new RequestKey(key.itService(), key.number() + 1000);

        inATransaction(() -> assertThatThrownBy(() -> locks.lock(missing)).isInstanceOf(NotFoundException.class));
    }

    private ServiceRequest unlocked() {
        return requests.findByKey(key).orElseThrow();
    }

    private static WorkflowStatus inProgress(ServiceRequest request) {
        return request.nextStatuses().stream()
                .filter(status -> status.category() == StatusCategory.IN_PROGRESS)
                .findFirst()
                .orElseThrow();
    }

    private void inATransaction(Runnable work) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> work.run());
    }
}
