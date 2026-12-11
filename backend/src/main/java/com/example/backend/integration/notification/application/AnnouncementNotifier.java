package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.AnnouncementNotices;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.selfservice.announcement.domain.AnnouncementMailed;
import com.example.backend.shared.application.SiteLinks;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class AnnouncementNotifier {

    private final Users users;
    private final Outbox outbox;
    private final SiteLinks site;

    AnnouncementNotifier(Users users, Outbox outbox, SiteLinks site) {
        this.users = users;
        this.outbox = outbox;
        this.site = site;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void mailed(AnnouncementMailed event) {
        AnnouncementNotices notices = new AnnouncementNotices(site.link(""));
        event.recipients().forEach(recipient -> {
            var notice = notices.forMailed(event, recipient);
            users.findById(recipient)
                    .ifPresent(user -> outbox.send(new Mail(user.email(), null, notice.subject(), notice.body())));
        });
    }
}
