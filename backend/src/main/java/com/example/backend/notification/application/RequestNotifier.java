package com.example.backend.notification.application;

import com.example.backend.identity.application.Users;
import com.example.backend.notification.domain.Mail;
import com.example.backend.notification.domain.Notice;
import com.example.backend.notification.domain.RequestNotices;
import com.example.backend.request.domain.ActivityRecorded;
import com.example.backend.request.domain.RequestSubmitted;
import java.net.URI;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class RequestNotifier {

    private final Users users;
    private final Outbox outbox;
    private final RequestNotices notices;

    RequestNotifier(Users users, Outbox outbox, @Value("${app.base-url}") URI baseUrl) {
        this.users = users;
        this.outbox = outbox;
        this.notices = new RequestNotices(baseUrl);
    }

    @TransactionalEventListener
    void submitted(RequestSubmitted event) {
        deliver(notices.forSubmission(event.request()));
    }

    @TransactionalEventListener
    void recorded(ActivityRecorded event) {
        deliver(notices.forActivity(event.request(), event.activity()));
    }

    private void deliver(List<Notice> pending) {
        for (Notice notice : pending) {
            users.findById(notice.recipient())
                    .ifPresent(user -> outbox.send(new Mail(user.email(), notice.subject(), notice.body())));
        }
    }
}
