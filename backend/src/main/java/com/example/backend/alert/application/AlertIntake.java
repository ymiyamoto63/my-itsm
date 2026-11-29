package com.example.backend.alert.application;

import com.example.backend.alert.domain.AlertRaised;
import com.example.backend.alert.domain.IncomingAlert;
import com.example.backend.alert.domain.IntakeOutcome;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.SecretToken;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.oncall.application.OnCallSchedules;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class AlertIntake {

    private final AlertIntegrations integrations;
    private final Alerts alerts;
    private final OnCallSchedules onCall;
    private final Users users;
    private final ApplicationEventPublisher events;

    public AlertIntake(
            AlertIntegrations integrations,
            Alerts alerts,
            OnCallSchedules onCall,
            Users users,
            ApplicationEventPublisher events) {
        this.integrations = integrations;
        this.alerts = alerts;
        this.onCall = onCall;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public IntakeOutcome receive(SecretToken presented, IncomingAlert incoming) {
        AlertIntegrations.Target target =
                integrations.receive(presented).orElseThrow(() -> new NotFoundException("no such alert integration"));
        if (incoming.resolved()) {
            return incoming.alias()
                    .flatMap(alias -> alerts.closeFromSource(target.integration(), alias))
                    .map(closed -> new IntakeOutcome(IntakeOutcome.Kind.CLOSED, closed.id()))
                    .orElseGet(() -> new IntakeOutcome(IntakeOutcome.Kind.IGNORED, null));
        }
        Optional<UserId> responder = onCall.onCallNow(target.key()).filter(this::isActive);
        Alerts.Raised raised = alerts.raise(target.project(), target.integration(), incoming, responder.orElse(null));
        if (!raised.created()) {
            return new IntakeOutcome(
                    IntakeOutcome.Kind.DEDUPLICATED, raised.alert().id());
        }
        List<UserId> recipients = responder
                .map(List::of)
                .orElseGet(() -> users.findByRoles(List.of(Role.ADMIN)).stream()
                        .map(User::id)
                        .toList());
        events.publishEvent(new AlertRaised(raised.alert(), recipients));
        return new IntakeOutcome(IntakeOutcome.Kind.CREATED, raised.alert().id());
    }

    private boolean isActive(UserId id) {
        return users.findAccountById(id)
                .filter(account -> !account.deactivated())
                .isPresent();
    }
}
