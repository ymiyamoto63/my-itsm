package com.example.backend.intake.application;

import com.example.backend.identity.application.CustomerAccounts;
import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.User;
import com.example.backend.intake.domain.InboundMail;
import com.example.backend.intake.domain.MailOutcome;
import com.example.backend.project.application.AgentScope;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.application.ProjectReach;
import com.example.backend.project.domain.MailRoute;
import com.example.backend.request.application.AttachmentStore;
import com.example.backend.request.application.Attachments;
import com.example.backend.request.application.ReporterReplies;
import com.example.backend.request.application.RequestHistory;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.request.application.StatusChanges;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.Attachment;
import com.example.backend.request.domain.FileUpload;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.workflow.domain.ReporterAction;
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
    private final AttachmentStore store;
    private final Attachments attachments;
    private final AgentScope scope;
    private final ProjectReach reach;

    public MailIntake(
            ProjectAdministration projects,
            Users users,
            ReceivedMails receivedMails,
            ServiceRequests requests,
            RequestHistory history,
            ReporterReplies replies,
            ApplicationEventPublisher events,
            StatusChanges statusChanges,
            CustomerAccounts customers,
            AttachmentStore store,
            Attachments attachments,
            AgentScope scope,
            ProjectReach reach) {
        this.projects = projects;
        this.users = users;
        this.receivedMails = receivedMails;
        this.requests = requests;
        this.history = history;
        this.replies = replies;
        this.events = events;
        this.statusChanges = statusChanges;
        this.customers = customers;
        this.store = store;
        this.attachments = attachments;
        this.scope = scope;
        this.reach = reach;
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
        Optional<User> known = users.findAccountByEmail(mail.from()).map(UserAccount::user);
        if (known.isEmpty() && !reach.admitsMailFrom(null, route.get().project())) {
            return MailOutcome.ignored(MailOutcome.Kind.NOT_ADMITTED);
        }
        Optional<User> sender = known.or(() -> customers.registerIfOpen(mail.from(), mail.senderDisplayName()));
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
        if (!reach.admitsMailFrom(sender.get(), route.get().project())) {
            return MailOutcome.ignored(MailOutcome.Kind.NOT_ADMITTED);
        }
        return open(route.get(), sender.get(), mail);
    }

    private boolean canAnswerByMail(ServiceRequest request, User sender) {
        return (sender.role().isStaff()
                        && scope.handlesMailFrom(sender, request.key().project()))
                || (request.isReportedBy(sender)
                        && request.status().category().reporterActions().contains(ReporterAction.REPLY));
    }

    private MailOutcome comment(ServiceRequest request, User sender, InboundMail mail) {
        String body = mail.reply();
        if (body.isEmpty() && mail.files().stream().noneMatch(FileUpload::fitsTheLimit)) {
            return MailOutcome.ignored(MailOutcome.Kind.EMPTY_REPLY);
        }
        List<Attachment> files = save(sender, mail);
        if (request.isReportedBy(sender)) {
            replies.reply(request, sender, body, files);
        } else {
            history.record(request, Actor.of(sender), new ActivityChange.Commented(body, false, files));
            requests.touch(request.id());
        }
        return new MailOutcome(MailOutcome.Kind.COMMENTED, request.key());
    }

    private List<Attachment> save(User sender, InboundMail mail) {
        return mail.files().stream()
                .filter(FileUpload::fitsTheLimit)
                .limit(Attachment.MAX_PER_COMMENT)
                .map(file -> store.save(sender.id(), file))
                .toList();
    }

    private MailOutcome open(MailRoute route, User reporter, InboundMail mail) {
        RequestContent content = new RequestContent(mail.summary(), mail.details(), List.of());
        ServiceRequest opened = requests.open(route.project(), route.requestType(), content, reporter.id(), null);
        attachments.attachToRequest(opened.id(), save(reporter, mail));
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(reporter));
        return new MailOutcome(MailOutcome.Kind.CREATED, opened.key());
    }
}
