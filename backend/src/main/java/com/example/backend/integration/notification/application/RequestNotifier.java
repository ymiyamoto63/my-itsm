package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.integration.notification.domain.Notice;
import com.example.backend.integration.notification.domain.RequestNotices;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.itservice.application.EmailChannels;
import com.example.backend.platform.itservice.domain.EmailChannel;
import com.example.backend.servicedesk.delegation.application.ApprovalDelegations;
import com.example.backend.servicedesk.request.domain.ActivityRecorded;
import com.example.backend.servicedesk.request.domain.ApprovalRequested;
import com.example.backend.servicedesk.request.domain.ReplyApprovalRequested;
import com.example.backend.servicedesk.request.domain.ReplyDeclined;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.task.domain.TaskAssigned;
import com.example.backend.shared.application.SiteLinks;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class RequestNotifier {

    private final Users users;
    private final Outbox outbox;
    private final EmailChannels emailChannels;
    private final CustomerNoticeTemplates templates;
    private final SiteLinks site;
    private final ApprovalDelegations delegations;

    RequestNotifier(
            Users users,
            Outbox outbox,
            EmailChannels emailChannels,
            CustomerNoticeTemplates templates,
            SiteLinks site,
            ApprovalDelegations delegations) {
        this.delegations = delegations;
        this.users = users;
        this.outbox = outbox;
        this.emailChannels = emailChannels;
        this.templates = templates;
        this.site = site;
    }

    private RequestNotices notices() {
        return new RequestNotices(site.link(""));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void submitted(RequestSubmitted event) {
        deliver(event.request(), notices().forSubmission(event.request(), templatesOf(event.request())));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void recorded(ActivityRecorded event) {
        deliver(
                event.request(),
                notices().forActivity(event.request(), event.activity(), templatesOf(event.request())));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void approvalRequested(ApprovalRequested event) {
        deliver(
                event.request(),
                notices()
                        .forApproval(
                                event.request(),
                                event.approvers(),
                                delegations.findByDelegators(event.approvers().stream()
                                        .map(Participant::id)
                                        .toList())));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void replyApprovalRequested(ReplyApprovalRequested event) {
        deliver(event.request(), notices().forReplyApproval(event.request(), event.reply(), event.approvers()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void replyDeclined(ReplyDeclined event) {
        deliver(event.request(), notices().forDeclinedReply(event.request(), event.reply()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void taskAssigned(TaskAssigned event) {
        deliver(event.request(), List.of(notices().forTask(event.request(), event.task(), event.assignee())));
    }

    private CustomerTemplates templatesOf(ServiceRequest request) {
        return templates.find(request.key().itService());
    }

    private void deliver(ServiceRequest request, List<Notice> pending) {
        EmailAddress replyTo = emailChannels
                .find(request.key().itService())
                .map(EmailChannel::address)
                .orElse(null);
        for (Notice notice : pending) {
            users.findById(notice.recipient())
                    .ifPresent(user -> outbox.send(new Mail(user.email(), replyTo, notice.subject(), notice.body())));
        }
    }
}
