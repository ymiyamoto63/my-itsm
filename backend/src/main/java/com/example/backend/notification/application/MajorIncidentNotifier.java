package com.example.backend.notification.application;

import com.example.backend.identity.application.Users;
import com.example.backend.majorincident.domain.MajorIncidentDeclared;
import com.example.backend.notification.domain.Mail;
import com.example.backend.notification.domain.MajorIncidentNotices;
import com.example.backend.tenant.application.TenantSite;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class MajorIncidentNotifier {

    private final Users users;
    private final Outbox outbox;
    private final TenantSite site;

    MajorIncidentNotifier(Users users, Outbox outbox, TenantSite site) {
        this.users = users;
        this.outbox = outbox;
        this.site = site;
    }

    @TransactionalEventListener
    void declared(MajorIncidentDeclared event) {
        MajorIncidentNotices notices = new MajorIncidentNotices(site.link(""));
        event.recipients().forEach(recipient -> {
            var notice = notices.forDeclared(event, recipient);
            users.findById(recipient)
                    .ifPresent(user -> outbox.send(new Mail(user.email(), null, notice.subject(), notice.body())));
        });
    }
}
