package com.example.backend.notification.application;

import com.example.backend.identity.domain.InvitationIssued;
import com.example.backend.identity.domain.PasswordResetRequested;
import com.example.backend.notification.domain.InvitationNotice;
import com.example.backend.notification.domain.PasswordResetNotice;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class AccountNotifier {

    private final Outbox outbox;

    AccountNotifier(Outbox outbox) {
        this.outbox = outbox;
    }

    @TransactionalEventListener
    void issued(InvitationIssued invitation) {
        outbox.send(InvitationNotice.of(invitation));
    }

    @TransactionalEventListener
    void resetRequested(PasswordResetRequested reset) {
        outbox.send(PasswordResetNotice.of(reset));
    }
}
