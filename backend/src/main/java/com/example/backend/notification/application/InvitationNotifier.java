package com.example.backend.notification.application;

import com.example.backend.identity.domain.InvitationIssued;
import com.example.backend.notification.domain.InvitationNotice;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class InvitationNotifier {

    private final Outbox outbox;

    InvitationNotifier(Outbox outbox) {
        this.outbox = outbox;
    }

    @TransactionalEventListener
    void issued(InvitationIssued invitation) {
        outbox.send(InvitationNotice.of(invitation));
    }
}
