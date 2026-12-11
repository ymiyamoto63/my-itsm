package com.example.backend.integration.intake.application;

import com.example.backend.integration.intake.domain.InboundMail;
import com.example.backend.integration.intake.domain.MailOutcome;
import com.example.backend.platform.identity.application.CustomerAccounts;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.domain.MailRoute;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.workflow.domain.ReporterAction;
import com.example.backend.servicedesk.request.application.AttachmentStore;
import com.example.backend.servicedesk.request.application.Attachments;
import com.example.backend.servicedesk.request.application.ReporterReplies;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.application.StaffReplies;
import com.example.backend.servicedesk.request.application.StatusChanges;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.FileUpload;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.MailGatewayOnly;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@MailGatewayOnly
public class MailIntake {

    private final ItServiceAdministration itServices;
    private final Users users;
    private final ReceivedMails receivedMails;
    private final ServiceRequests requests;
    private final ReporterReplies replies;
    private final ApplicationEventPublisher events;
    private final StatusChanges statusChanges;
    private final CustomerAccounts customers;
    private final AttachmentStore store;
    private final Attachments attachments;
    private final AgentScope scope;
    private final ItServiceReach reach;
    private final StaffReplies staffReplies;
    private final Organizations organizations;

    public MailIntake(
            ItServiceAdministration itServices,
            Users users,
            ReceivedMails receivedMails,
            ServiceRequests requests,
            ReporterReplies replies,
            ApplicationEventPublisher events,
            StatusChanges statusChanges,
            CustomerAccounts customers,
            AttachmentStore store,
            Attachments attachments,
            AgentScope scope,
            ItServiceReach reach,
            StaffReplies staffReplies,
            Organizations organizations) {
        this.staffReplies = staffReplies;
        this.organizations = organizations;
        this.itServices = itServices;
        this.users = users;
        this.receivedMails = receivedMails;
        this.requests = requests;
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
        Optional<MailRoute> route = itServices.routeFor(mail.recipients());
        if (route.isEmpty()) {
            return MailOutcome.ignored(MailOutcome.Kind.NO_SERVICE);
        }
        Optional<User> known = users.findAccountByEmail(mail.from()).map(UserAccount::user);
        if (known.isEmpty()
                && !reach.admitsMailFrom(
                        null, route.get().itService(), route.get().requestType().id())) {
            return MailOutcome.ignored(MailOutcome.Kind.NOT_ADMITTED);
        }
        Optional<User> sender = known.or(() -> customers.registerIfOpen(mail.from(), mail.senderDisplayName()));
        if (sender.isEmpty()) {
            return MailOutcome.ignored(MailOutcome.Kind.UNKNOWN_SENDER);
        }
        Optional<ServiceRequest> thread = mail.referencedRequestIn(
                        route.get().itService().key())
                .flatMap(key -> requests.findByKey(key)
                        .or(() -> requests.findMovedFrom(key).flatMap(requests::findByKey)))
                .filter(request -> canAnswerByMail(request, sender.get()));
        if (thread.isPresent()) {
            MailOutcome commented = comment(thread.get(), sender.get(), mail);
            if (commented.kind() == MailOutcome.Kind.COMMENTED) {
                shareWithCopiedCustomers(thread.get(), sender.get(), mail);
            }
            return commented;
        }
        if (!reach.admitsMailFrom(
                sender.get(), route.get().itService(), route.get().requestType().id())) {
            return MailOutcome.ignored(MailOutcome.Kind.NOT_ADMITTED);
        }
        ServiceRequest opened = open(route.get(), sender.get(), mail);
        shareWithCopiedCustomers(opened, sender.get(), mail);
        return new MailOutcome(MailOutcome.Kind.CREATED, opened.key());
    }

    private boolean canAnswerByMail(ServiceRequest request, User sender) {
        return (sender.role().isStaff()
                        && scope.handlesMailFrom(sender, request.key().itService()))
                || (request.isVisibleTo(sender, organizations.membershipsOf(sender.id()))
                        && request.mayTake(sender, ReporterAction.REPLY)
                        && request.status().category().reporterActions().contains(ReporterAction.REPLY));
    }

    private void shareWithCopiedCustomers(ServiceRequest request, User sender, InboundMail mail) {
        if (!mail.senderVerified() || !(sender.role().isStaff() || request.isReportedBy(sender))) {
            return;
        }
        int added = 0;
        Memberships reporters = organizations.membershipsOf(request.reporter().id());
        for (EmailAddress copied : mail.recipients()) {
            if (!request.hasRoomForParticipants(added + 1)) {
                break;
            }
            Optional<User> customer = copied.equals(mail.from())
                    ? Optional.empty()
                    : users.findAccountByEmail(copied).map(UserAccount::user);
            if (customer.isPresent()
                    && !request.participates(customer.get())
                    && request.mayTakePart(
                            customer.get(),
                            reporters,
                            organizations.membershipsOf(customer.get().id()),
                            reach.servesByMail(customer.get(), request.key().itService()))) {
                requests.addParticipant(request.id(), customer.get().id());
                added++;
            }
        }
    }

    private MailOutcome comment(ServiceRequest request, User sender, InboundMail mail) {
        String body = mail.reply();
        if (body.isEmpty() && mail.files().stream().noneMatch(FileUpload::fitsTheLimit)) {
            return MailOutcome.ignored(MailOutcome.Kind.EMPTY_REPLY);
        }
        boolean customerSide = request.isReportedBy(sender) || !sender.role().isStaff();
        boolean internal = !customerSide && !mail.senderVerified();
        if (!customerSide && !internal && staffReplies.lackApprover(request, sender)) {
            return MailOutcome.ignored(MailOutcome.Kind.NO_APPROVER);
        }
        List<Attachment> files = save(sender, mail);
        if (customerSide) {
            replies.reply(request, sender, body, files);
        } else {
            staffReplies.send(request, sender, new ActivityChange.Commented(body, internal, files));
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

    private ServiceRequest open(MailRoute route, User reporter, InboundMail mail) {
        RequestContent content = new RequestContent(mail.summary(), mail.details(), List.of());
        ServiceRequest opened = requests.open(route.itService(), route.requestType(), content, reporter.id(), null);
        attachments.attachToRequest(opened.id(), save(reporter, mail));
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(reporter));
        return opened;
    }
}
