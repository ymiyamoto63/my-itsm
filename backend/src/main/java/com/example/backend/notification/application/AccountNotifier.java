package com.example.backend.notification.application;

import com.example.backend.identity.domain.AdministratorInvited;
import com.example.backend.identity.domain.InvitationIssued;
import com.example.backend.identity.domain.PasswordResetRequested;
import com.example.backend.identity.domain.SignUpRequested;
import com.example.backend.notification.domain.AdministratorInvitationNotice;
import com.example.backend.notification.domain.InvitationNotice;
import com.example.backend.notification.domain.PasswordResetNotice;
import com.example.backend.notification.domain.SignUpNotice;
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
    void administratorInvited(AdministratorInvited invitation) {
        outbox.send(AdministratorInvitationNotice.of(invitation));
    }

    @TransactionalEventListener
    void signUpRequested(SignUpRequested signUp) {
        outbox.send(SignUpNotice.of(signUp));
    }

    @TransactionalEventListener
    void resetRequested(PasswordResetRequested reset) {
        outbox.send(PasswordResetNotice.of(reset));
    }
}
