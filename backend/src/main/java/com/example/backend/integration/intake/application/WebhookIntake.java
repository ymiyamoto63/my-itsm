package com.example.backend.integration.intake.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.WebhookAdministration;
import com.example.backend.platform.itservice.domain.WebhookRoute;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.application.StatusChanges;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class WebhookIntake {

    private final WebhookAdministration webhooks;
    private final Users users;
    private final ServiceRequests requests;
    private final ApplicationEventPublisher events;
    private final StatusChanges statusChanges;

    public WebhookIntake(
            WebhookAdministration webhooks,
            Users users,
            ServiceRequests requests,
            ApplicationEventPublisher events,
            StatusChanges statusChanges) {
        this.webhooks = webhooks;
        this.users = users;
        this.requests = requests;
        this.events = events;
        this.statusChanges = statusChanges;
    }

    @Transactional
    public RequestKey receive(SecretToken presented, RequestContent content) {
        WebhookRoute route = webhooks.receive(presented).orElseThrow(() -> new NotFoundException("no such webhook"));
        User reporter =
                users.findAccountById(route.reporter()).map(UserAccount::user).orElseThrow();
        ServiceRequest opened = requests.open(route.itService(), route.requestType(), content, reporter.id(), null);
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(reporter));
        return opened.key();
    }
}
