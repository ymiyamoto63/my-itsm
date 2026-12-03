package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.organization.application.Organizations;
import com.example.backend.organization.domain.Organization;
import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.Attachment;
import com.example.backend.request.domain.AttachmentId;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.domain.ServiceAccountId;
import com.example.backend.workflow.application.ProjectWorkflows;
import com.example.backend.workflow.domain.ReporterAction;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class RequestPortal {

    private final ProjectAdministration projects;
    private final ServiceRequests requests;
    private final RequestActivities activities;
    private final ReporterReplies replies;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;
    private final Organizations organizations;
    private final ProjectWorkflows workflows;
    private final PendingAttachments attachments;

    public RequestPortal(
            ProjectAdministration projects,
            ServiceRequests requests,
            RequestActivities activities,
            ReporterReplies replies,
            StatusChanges statusChanges,
            ApplicationEventPublisher events,
            Organizations organizations,
            ProjectWorkflows workflows,
            PendingAttachments attachments) {
        this.projects = projects;
        this.requests = requests;
        this.activities = activities;
        this.replies = replies;
        this.statusChanges = statusChanges;
        this.events = events;
        this.organizations = organizations;
        this.workflows = workflows;
        this.attachments = attachments;
    }

    @Transactional
    public ServiceRequest submit(
            User reporter,
            ProjectKey projectKey,
            RequestTypeId typeId,
            String summary,
            String details,
            Map<FieldId, String> values,
            @Nullable OrganizationId sharedWith,
            List<AttachmentId> attachmentIds) {
        return submit(
                reporter,
                projectKey,
                typeId,
                summary,
                details,
                values,
                sharedWith,
                attachmentIds,
                CurrentServiceAccounts.requireTarget());
    }

    @Transactional
    public ServiceRequest submit(
            User reporter,
            ProjectKey projectKey,
            RequestTypeId typeId,
            String summary,
            String details,
            Map<FieldId, String> values,
            @Nullable OrganizationId sharedWith,
            List<AttachmentId> attachmentIds,
            ServiceAccountId serviceAccount) {
        RequestType type = projects.getRequestTypeFor(reporter, projectKey, typeId);
        List<Attachment> files = attachments.claim(reporter, attachmentIds);
        RequestContent content = RequestContent.fill(type, summary, details, values);
        requireOwnOrganization(reporter, sharedWith);
        ServiceRequest submitted = requests.open(
                projects.getProject(projectKey), type, content, reporter.id(), sharedWith, serviceAccount);
        attachments.attachToRequest(submitted.id(), files);
        events.publishEvent(new RequestSubmitted(submitted));
        statusChanges.arrived(submitted, Actor.of(reporter));
        return get(reporter, submitted.key());
    }

    @Transactional
    public ServiceRequest share(User reporter, RequestKey key, @Nullable OrganizationId sharedWith) {
        ServiceRequest request = get(reporter, key);
        if (!request.isReportedBy(reporter)) {
            throw new ForbiddenException("only the reporter can change who sees " + key.value());
        }
        requireOwnOrganization(reporter, sharedWith);
        requests.share(request.id(), sharedWith);
        return get(reporter, key);
    }

    private void requireOwnOrganization(User reporter, @Nullable OrganizationId sharedWith) {
        if (sharedWith != null && !organizationIdsOf(reporter).contains(sharedWith)) {
            throw new InvalidInputException("a request can be shared only with an organization of the reporter");
        }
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
        return requests.findByKey(key).filter(request -> request.isVisibleTo(viewer, organizationIdsOf(viewer)));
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
                request, Actor.of(reporter), workflows.find(key.project()).resolution());
        return get(reporter, key);
    }

    @Transactional
    public ServiceRequest reopen(User reporter, RequestKey key) {
        ServiceRequest request = ownRequest(reporter, key, ReporterAction.REOPEN);
        statusChanges.move(
                request, Actor.of(reporter), workflows.find(key.project()).initialStatus());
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

    private List<OrganizationId> organizationIdsOf(User viewer) {
        return organizations.findByMember(viewer.id()).stream()
                .map(Organization::id)
                .toList();
    }
}
