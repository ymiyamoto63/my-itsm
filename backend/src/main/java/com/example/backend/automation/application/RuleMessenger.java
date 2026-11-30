package com.example.backend.automation.application;

import com.example.backend.automation.domain.AutomationRule;
import com.example.backend.automation.domain.ChatPayload;
import com.example.backend.automation.domain.RuleAction;
import com.example.backend.automation.domain.Trigger;
import com.example.backend.automation.domain.WebhookEvent;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.User;
import com.example.backend.notification.application.Outbox;
import com.example.backend.notification.domain.Mail;
import com.example.backend.request.domain.ServiceRequest;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class RuleMessenger {

    private final Users users;
    private final Outbox outbox;
    private final Webhooks webhooks;
    private final URI baseUrl;

    RuleMessenger(Users users, Outbox outbox, Webhooks webhooks, @Value("${app.base-url}") URI baseUrl) {
        this.users = users;
        this.outbox = outbox;
        this.webhooks = webhooks;
        this.baseUrl = baseUrl;
    }

    void notify(ServiceRequest request, RuleAction.Notify notify) {
        recipientOf(request, notify)
                .ifPresent(to -> outbox.send(new Mail(
                        to,
                        null,
                        "[" + request.key().value() + "] " + notify.subject(),
                        notify.body() + "\n\n" + request.key().value() + " "
                                + request.content().summary() + "\n"
                                + baseUrl.resolve(pathFor(notify.recipient())
                                        + request.key().value()) + "\n")));
    }

    void call(AutomationRule rule, Trigger trigger, ServiceRequest request, RuleAction.CallWebhook webhook) {
        webhooks.post(webhook.url(), WebhookEvent.of(rule, trigger, request, baseUrl, Instant.now()));
    }

    void chat(AutomationRule rule, Trigger trigger, ServiceRequest request, RuleAction.PostToChat chat) {
        webhooks.post(
                chat.url(),
                ChatPayload.of(
                        chat.service(),
                        chat.message(),
                        WebhookEvent.of(rule, trigger, request, baseUrl, Instant.now())));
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
        return recipient == RuleAction.Recipient.REPORTER ? "/requests/" : "/queue/";
    }
}
