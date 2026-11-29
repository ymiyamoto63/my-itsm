package com.example.backend.notification.application;

import com.example.backend.alert.domain.AlertEscalated;
import com.example.backend.alert.domain.AlertRaised;
import com.example.backend.identity.application.Users;
import com.example.backend.notification.domain.AlertNotices;
import com.example.backend.notification.domain.Mail;
import com.example.backend.notification.domain.Notice;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class AlertNotifier {

    private final Users users;
    private final Outbox outbox;
    private final AlertNotices notices;

    AlertNotifier(Users users, Outbox outbox, @Value("${app.base-url}") URI baseUrl) {
        this.users = users;
        this.outbox = outbox;
        this.notices = new AlertNotices(baseUrl);
    }

    @TransactionalEventListener
    void raised(AlertRaised event) {
        event.recipients().forEach(recipient -> deliver(notices.forRaised(event.alert(), recipient)));
    }

    @TransactionalEventListener
    void escalated(AlertEscalated event) {
        event.recipients().forEach(recipient -> deliver(notices.forEscalated(event.alert(), event.step(), recipient)));
    }

    private void deliver(Notice notice) {
        users.findById(notice.recipient())
                .ifPresent(user -> outbox.send(new Mail(user.email(), null, notice.subject(), notice.body())));
    }
}
