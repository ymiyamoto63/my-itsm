package com.example.backend.notification.application;

import com.example.backend.alert.domain.Alert;
import com.example.backend.alert.domain.AlertEscalated;
import com.example.backend.alert.domain.AlertRaised;
import com.example.backend.identity.application.Users;
import com.example.backend.notification.domain.AlertNotices;
import com.example.backend.notification.domain.Mail;
import com.example.backend.notification.domain.Notice;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.tenant.application.TenantSite;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class AlertNotifier {

    private final Users users;
    private final Outbox outbox;
    private final TenantSite site;
    private final ServiceAccountSelection serviceAccounts;

    AlertNotifier(Users users, Outbox outbox, TenantSite site, ServiceAccountSelection serviceAccounts) {
        this.users = users;
        this.outbox = outbox;
        this.site = site;
        this.serviceAccounts = serviceAccounts;
    }

    private AlertNotices notices() {
        return new AlertNotices(site.link(""));
    }

    @TransactionalEventListener
    void raised(AlertRaised event) {
        event.recipients().forEach(recipient -> deliver(event.alert(), notices().forRaised(event.alert(), recipient)));
    }

    @TransactionalEventListener
    void escalated(AlertEscalated event) {
        event.recipients()
                .forEach(recipient ->
                        deliver(event.alert(), notices().forEscalated(event.alert(), event.step(), recipient)));
    }

    private void deliver(Alert alert, Notice notice) {
        users.findById(notice.recipient())
                .filter(user -> serviceAccounts.canSee(user, alert.serviceAccount()))
                .ifPresent(user -> outbox.send(new Mail(user.email(), null, notice.subject(), notice.body())));
    }
}
