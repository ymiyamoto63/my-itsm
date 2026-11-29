package com.example.backend.request.application;

import com.example.backend.identity.application.CustomerAccounts;
import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.User;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.MailRoute;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.InboundMail;
import com.example.backend.request.domain.MailOutcome;
import com.example.backend.request.domain.ReporterAction;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.MailGatewayOnly;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@MailGatewayOnly
public class MailIntake {

    private final ProjectAdministration projects;
    private final Users users;
    private final ReceivedMails receivedMails;
    private final ServiceRequests requests;
    private final RequestHistory history;
    private final ReporterReplies replies;
    private final ApplicationEventPublisher events;
    private final StatusChanges statusChanges;
    private final CustomerAccounts customers;

    public MailIntake(
            ProjectAdministration projects,
            Users users,
            ReceivedMails receivedMails,
            ServiceRequests requests,
            RequestHistory history,
            ReporterReplies replies,
            ApplicationEventPublisher events,
            StatusChanges statusChanges,
            CustomerAccounts customers) {
        this.projects = projects;
        this.users = users;
        this.receivedMails = receivedMails;
        this.requests = requests;
        this.history = history;
        this.replies = replies;
        this.events = events;
        this.statusChanges = statusChanges;
        this.customers = customers;
    }

    @Transactional
    public MailOutcome receive(InboundMail mail) {
        if (!receivedMails.markReceived(mail.messageId())) {
            return MailOutcome.ignored(MailOutcome.Kind.DUPLICATE);
        }
        if (mail.automated()) {
            return MailOutcome.ignored(MailOutcome.Kind.AUTOMATED);
        }
        Optional<MailRoute> route = projects.routeFor(mail.recipients());
        if (route.isEmpty()) {
            return MailOutcome.ignored(MailOutcome.Kind.NO_PROJECT);
        }
        Optional<User> sender = users.findAccountByEmail(mail.from())
                .map(UserAccount::user)
                .or(() -> customers.registerIfOpen(mail.from(), mail.senderDisplayName()));
        if (sender.isEmpty()) {
            return MailOutcome.ignored(MailOutcome.Kind.UNKNOWN_SENDER);
        }
        Optional<ServiceRequest> thread = mail.referencedRequestIn(
                        route.get().project().key())
                .flatMap(requests::findByKey)
                .filter(request -> canAnswerByMail(request, sender.get()));
        if (thread.isPresent()) {
            return comment(thread.get(), sender.get(), mail);
        }
        return open(route.get(), sender.get(), mail);
    }

    private static boolean canAnswerByMail(ServiceRequest request, User sender) {
        return sender.role().isStaff()
                || (request.isReportedBy(sender)
                        && request.status().category().reporterActions().contains(ReporterAction.REPLY));
    }

    private MailOutcome comment(ServiceRequest request, User sender, InboundMail mail) {
        String body = mail.reply();
        if (body.isEmpty()) {
            return MailOutcome.ignored(MailOutcome.Kind.EMPTY_REPLY);
        }
        if (request.isReportedBy(sender)) {
            replies.reply(request, sender, body, List.of());
        } else {
            history.record(request, Actor.of(sender), new ActivityChange.Commented(body, false));
            requests.touch(request.id());
        }
        return new MailOutcome(MailOutcome.Kind.COMMENTED, request.key());
    }

    private MailOutcome open(MailRoute route, User reporter, InboundMail mail) {
        RequestContent content = new RequestContent(mail.summary(), mail.details(), List.of());
        ServiceRequest opened = requests.open(route.project(), route.requestType(), content, reporter.id(), null);
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(reporter));
        return new MailOutcome(MailOutcome.Kind.CREATED, opened.key());
    }
}
