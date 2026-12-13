package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.ChatPayload;
import com.example.backend.integration.automation.domain.RuleAction;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.integration.automation.domain.WebhookEvent;
import com.example.backend.integration.notification.application.Outbox;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.SiteLinks;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class RuleMessenger {

    private final Users users;
    private final Outbox outbox;
    private final WebhookOutbox webhooks;
    private final SiteLinks site;
    private final Clock clock;

    RuleMessenger(Users users, Outbox outbox, WebhookOutbox webhooks, SiteLinks site, Clock clock) {
        this.clock = clock;
        this.users = users;
        this.outbox = outbox;
        this.webhooks = webhooks;
        this.site = site;
    }

    void notify(ServiceRequest request, RuleAction.Notify notify) {
        recipientOf(request, notify)
                .ifPresent(to -> outbox.send(new Mail(
                        to,
                        null,
                        "[" + request.key().value() + "] " + notify.subject(),
                        notify.body() + "\n\n" + request.key().value() + " "
                                + request.content().summary() + "\n"
                                + site.link(pathFor(notify.recipient())
                                        + request.key().value()) + "\n")));
    }

    void call(AutomationRule rule, Trigger trigger, ServiceRequest request, RuleAction.CallWebhook webhook) {
        webhooks.send(
                rule.id(),
                request.id(),
                webhook.url(),
                WebhookEvent.of(rule, trigger, request, site.link(""), clock.instant()));
    }

    void chat(AutomationRule rule, Trigger trigger, ServiceRequest request, RuleAction.PostToChat chat) {
        webhooks.send(
                rule.id(),
                request.id(),
                chat.url(),
                ChatPayload.of(
                        chat.service(),
                        chat.message(),
                        WebhookEvent.of(rule, trigger, request, site.link(""), clock.instant())));
    }

    private Optional<EmailAddress> recipientOf(ServiceRequest request, RuleAction.Notify notify) {
        return switch (notify.recipient()) {
            case REPORTER -> emailOf(request.reporter());
            case ASSIGNEE -> Optional.ofNullable(request.assignee()).flatMap(this::emailOf);
            case ADDRESS -> Optional.ofNullable(notify.address());
        };
    }

    private Optional<EmailAddress> emailOf(Participant participant) {
        return users.findById(participant.id()).map(User::email);
    }

    private static String pathFor(RuleAction.Recipient recipient) {
        return recipient == RuleAction.Recipient.REPORTER ? "requests/" : "queue/";
    }
}
