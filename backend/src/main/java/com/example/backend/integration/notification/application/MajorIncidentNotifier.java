package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.MajorIncidentNotices;
import com.example.backend.itsm.majorincident.domain.MajorIncidentDeclared;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.shared.application.SiteLinks;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class MajorIncidentNotifier {

    private final Users users;
    private final Outbox outbox;
    private final SiteLinks site;

    MajorIncidentNotifier(Users users, Outbox outbox, SiteLinks site) {
        this.users = users;
        this.outbox = outbox;
        this.site = site;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void declared(MajorIncidentDeclared event) {
        MajorIncidentNotices notices = new MajorIncidentNotices(site.link(""));
        event.recipients().forEach(recipient -> {
            var notice = notices.forDeclared(event, recipient);
            users.findById(recipient)
                    .ifPresent(user -> outbox.send(new Mail(user.email(), null, notice.subject(), notice.body())));
        });
    }
}
