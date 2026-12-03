package com.example.backend.notification.application;

import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.notification.domain.CustomerTemplates;
import com.example.backend.notification.domain.Mail;
import com.example.backend.notification.domain.Notice;
import com.example.backend.notification.domain.RequestNotices;
import com.example.backend.project.application.EmailChannels;
import com.example.backend.project.domain.EmailChannel;
import com.example.backend.request.domain.ActivityRecorded;
import com.example.backend.request.domain.ApprovalRequested;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.task.domain.TaskAssigned;
import com.example.backend.tenant.application.TenantSite;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class RequestNotifier {

    private final Users users;
    private final Outbox outbox;
    private final EmailChannels emailChannels;
    private final CustomerNoticeTemplates templates;
    private final TenantSite site;
    private final ServiceAccountSelection serviceAccounts;

    RequestNotifier(
            Users users,
            Outbox outbox,
            EmailChannels emailChannels,
            CustomerNoticeTemplates templates,
            TenantSite site,
            ServiceAccountSelection serviceAccounts) {
        this.users = users;
        this.outbox = outbox;
        this.emailChannels = emailChannels;
        this.templates = templates;
        this.site = site;
        this.serviceAccounts = serviceAccounts;
    }

    private RequestNotices notices() {
        return new RequestNotices(site.link(""));
    }

    @TransactionalEventListener
    void submitted(RequestSubmitted event) {
        deliver(event.request(), notices().forSubmission(event.request(), templatesOf(event.request())));
    }

    @TransactionalEventListener
    void recorded(ActivityRecorded event) {
        deliver(
                event.request(),
                notices().forActivity(event.request(), event.activity(), templatesOf(event.request())));
    }

    @TransactionalEventListener
    void approvalRequested(ApprovalRequested event) {
        deliver(event.request(), notices().forApproval(event.request(), event.approvers()));
    }

    @TransactionalEventListener
    void taskAssigned(TaskAssigned event) {
        deliver(event.request(), List.of(notices().forTask(event.request(), event.task(), event.assignee())));
    }

    private CustomerTemplates templatesOf(ServiceRequest request) {
        return templates.find(request.key().project());
    }

    private void deliver(ServiceRequest request, List<Notice> pending) {
        EmailAddress replyTo = emailChannels
                .find(request.key().project())
                .map(EmailChannel::address)
                .orElse(null);
        for (Notice notice : pending) {
            users.findById(notice.recipient())
                    .filter(user -> serviceAccounts.canSee(user, request.serviceAccount()))
                    .ifPresent(user -> outbox.send(new Mail(user.email(), replyTo, notice.subject(), notice.body())));
        }
    }
}
