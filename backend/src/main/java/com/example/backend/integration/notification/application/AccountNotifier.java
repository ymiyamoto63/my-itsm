package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.InvitationNotice;
import com.example.backend.integration.notification.domain.PasswordResetNotice;
import com.example.backend.integration.notification.domain.SignUpNotice;
import com.example.backend.platform.identity.domain.InvitationIssued;
import com.example.backend.platform.identity.domain.PasswordResetRequested;
import com.example.backend.platform.identity.domain.SignUpRequested;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class AccountNotifier {

    private final Outbox outbox;

    AccountNotifier(Outbox outbox) {
        this.outbox = outbox;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void issued(InvitationIssued invitation) {
        outbox.send(InvitationNotice.of(invitation));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void signUpRequested(SignUpRequested signUp) {
        outbox.send(SignUpNotice.of(signUp));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void resetRequested(PasswordResetRequested reset) {
        outbox.send(PasswordResetNotice.of(reset));
    }
}
