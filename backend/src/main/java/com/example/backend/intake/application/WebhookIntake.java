package com.example.backend.intake.application;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.SecretToken;
import com.example.backend.identity.domain.User;
import com.example.backend.intake.domain.WebhookAlert;
import com.example.backend.intake.domain.WebhookOutcome;
import com.example.backend.project.application.WebhookAdministration;
import com.example.backend.project.domain.WebhookRoute;
import com.example.backend.request.application.RequestHistory;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.request.application.StatusChanges;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.NotFoundException;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class WebhookIntake {

    private final WebhookAdministration webhooks;
    private final Users users;
    private final ServiceRequests requests;
    private final WebhookAlerts alerts;
    private final RequestHistory history;
    private final ApplicationEventPublisher events;
    private final StatusChanges statusChanges;
    private final ServiceAccountSelection serviceAccounts;

    public WebhookIntake(
            WebhookAdministration webhooks,
            Users users,
            ServiceRequests requests,
            WebhookAlerts alerts,
            RequestHistory history,
            ApplicationEventPublisher events,
            StatusChanges statusChanges,
            ServiceAccountSelection serviceAccounts) {
        this.webhooks = webhooks;
        this.users = users;
        this.requests = requests;
        this.alerts = alerts;
        this.history = history;
        this.events = events;
        this.statusChanges = statusChanges;
        this.serviceAccounts = serviceAccounts;
    }

    @Transactional
    public WebhookOutcome receive(SecretToken presented, WebhookAlert alert) {
        WebhookRoute route = webhooks.receive(presented).orElseThrow(() -> new NotFoundException("no such webhook"));
        User reporter =
                users.findAccountById(route.reporter()).map(UserAccount::user).orElseThrow();
        Optional<ServiceRequest> ongoing = alert.key()
                .flatMap(key -> alerts.find(route.webhook(), key))
                .flatMap(requests::findByKey)
                .filter(request -> request.status().category().isOpen());
        if (ongoing.isPresent()) {
            history.record(ongoing.get(), Actor.of(reporter), new ActivityChange.Commented(alert.comment(), false));
            requests.touch(ongoing.get().id());
            return new WebhookOutcome(
                    WebhookOutcome.Kind.COMMENTED, ongoing.get().key());
        }
        ServiceRequest opened = requests.open(
                route.project(),
                route.requestType(),
                alert.content(),
                reporter.id(),
                null,
                serviceAccounts.homeOf(reporter.id()));
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(reporter));
        alert.key().ifPresent(key -> alerts.link(route.webhook(), key, opened.id()));
        return new WebhookOutcome(WebhookOutcome.Kind.CREATED, opened.key());
    }
}
