package com.example.backend.integration.notification.application;

import com.example.backend.alerting.alert.domain.AlertEscalated;
import com.example.backend.alerting.alert.domain.AlertRaised;
import com.example.backend.integration.notification.domain.AlertNotices;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.Notice;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.shared.application.SiteLinks;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class AlertNotifier {

    private final Users users;
    private final Outbox outbox;
    private final SiteLinks site;

    AlertNotifier(Users users, Outbox outbox, SiteLinks site) {
        this.users = users;
        this.outbox = outbox;
        this.site = site;
    }

    private AlertNotices notices() {
        return new AlertNotices(site.link(""));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void raised(AlertRaised event) {
        event.recipients().forEach(recipient -> deliver(notices().forRaised(event.alert(), recipient)));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void escalated(AlertEscalated event) {
        event.recipients()
                .forEach(recipient -> deliver(notices().forEscalated(event.alert(), event.step(), recipient)));
    }

    private void deliver(Notice notice) {
        users.findById(notice.recipient())
                .ifPresent(user -> outbox.send(new Mail(user.email(), null, notice.subject(), notice.body())));
    }
}
