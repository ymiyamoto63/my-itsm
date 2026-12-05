package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.SharingTarget;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.application.SupportDeskReach;
import com.example.backend.platform.supportdesk.domain.FieldId;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.application.SupportDeskWorkflows;
import com.example.backend.platform.workflow.domain.ReporterAction;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class RequestPortal {

    private final SupportDeskAdministration supportDesks;
    private final ServiceRequests requests;
    private final RequestActivities activities;
    private final ReporterReplies replies;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;
    private final Organizations organizations;
    private final SupportDeskWorkflows workflows;
    private final PendingAttachments attachments;
    private final SupportDeskReach reach;

    public RequestPortal(
            SupportDeskAdministration supportDesks,
            ServiceRequests requests,
            RequestActivities activities,
            ReporterReplies replies,
            StatusChanges statusChanges,
            ApplicationEventPublisher events,
            Organizations organizations,
            SupportDeskWorkflows workflows,
            PendingAttachments attachments,
            SupportDeskReach reach) {
        this.supportDesks = supportDesks;
        this.requests = requests;
        this.activities = activities;
        this.replies = replies;
        this.statusChanges = statusChanges;
        this.events = events;
        this.organizations = organizations;
        this.workflows = workflows;
        this.attachments = attachments;
        this.reach = reach;
    }

    @Transactional
    public ServiceRequest submit(
            User reporter,
            SupportDeskKey supportDeskKey,
            RequestTypeId typeId,
            String summary,
            String details,
            Map<FieldId, String> values,
            @Nullable UUID sharedWith,
            List<AttachmentId> attachmentIds) {
        RequestType type = supportDesks.getRequestTypeFor(reporter, supportDeskKey, typeId);
        List<Attachment> files = attachments.claim(reporter, attachmentIds);
        RequestContent content = RequestContent.fill(type, summary, details, values);
        SharingTarget target = sharingTarget(reporter, supportDeskKey, sharedWith);
        ServiceRequest submitted =
                requests.open(supportDesks.getSupportDesk(supportDeskKey), type, content, reporter.id(), target);
        attachments.attachToRequest(submitted.id(), files);
        events.publishEvent(new RequestSubmitted(submitted));
        statusChanges.arrived(submitted, Actor.of(reporter));
        return get(reporter, submitted.key());
    }

    @Transactional
    public ServiceRequest share(User reporter, RequestKey key, @Nullable UUID sharedWith) {
        ServiceRequest request = get(reporter, key);
        if (!request.isReportedBy(reporter)) {
            throw new ForbiddenException("only the reporter can change who sees " + key.value());
        }
        requests.share(request.id(), sharingTarget(reporter, key.supportDesk(), sharedWith));
        return get(reporter, key);
    }

    private @Nullable SharingTarget sharingTarget(
            User reporter, SupportDeskKey supportDesk, @Nullable UUID sharedWith) {
        if (sharedWith == null) {
            return null;
        }
        return reach.sharable(reporter, supportDesk, sharedWith)
                .orElseThrow(() -> new InvalidInputException(
                        "a request can be shared only with an organization or a company of the reporter that the"
                                + " supportDesk serves"));
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> listMine(User customer) {
        return requests.findVisibleToCustomer(customer.id());
    }

    @Transactional(readOnly = true)
    public ServiceRequest get(User viewer, RequestKey key) {
        return visible(viewer, key).orElseThrow(() -> new NotFoundException("no request " + key.value()));
    }

    @Transactional(readOnly = true)
    public boolean canSee(User viewer, RequestKey key) {
        return visible(viewer, key).isPresent();
    }

    private Optional<ServiceRequest> visible(User viewer, RequestKey key) {
        return requests.findByKey(key)
                .filter(request -> request.isVisibleTo(viewer, organizations.membershipsOf(viewer.id())));
    }

    @Transactional(readOnly = true)
    public List<Activity> activity(User viewer, RequestKey key) {
        return activities.findByRequest(get(viewer, key).id()).stream()
                .filter(activity -> activity.isVisibleTo(viewer))
                .toList();
    }

    @Transactional
    public Activity reply(User customer, RequestKey key, String body, List<AttachmentId> attachmentIds) {
        ServiceRequest request = ownRequest(customer, key, ReporterAction.REPLY);
        return replies.reply(request, customer, body, attachments.claim(customer, attachmentIds));
    }

    @Transactional
    public ServiceRequest resolve(User reporter, RequestKey key) {
        ServiceRequest request = ownRequest(reporter, key, ReporterAction.RESOLVE);
        statusChanges.move(
                request, Actor.of(reporter), workflows.find(key.supportDesk()).resolution());
        return get(reporter, key);
    }

    @Transactional
    public ServiceRequest reopen(User reporter, RequestKey key) {
        ServiceRequest request = ownRequest(reporter, key, ReporterAction.REOPEN);
        statusChanges.move(
                request, Actor.of(reporter), workflows.find(key.supportDesk()).initialStatus());
        return get(reporter, key);
    }

    private ServiceRequest ownRequest(User reporter, RequestKey key, ReporterAction action) {
        ServiceRequest request = get(reporter, key);
        if (!request.mayTake(reporter, action)) {
            throw new ForbiddenException("only the reporter can do this on " + key.value());
        }
        if (!request.status().category().reporterActions().contains(action)) {
            throw new InvalidInputException("a " + request.status().name() + " request does not allow " + action);
        }
        return request;
    }
}
