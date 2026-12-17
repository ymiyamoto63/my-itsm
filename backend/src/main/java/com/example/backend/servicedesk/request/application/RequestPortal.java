package com.example.backend.servicedesk.request.application;

import com.example.backend.configuration.asset.application.Assets;
import com.example.backend.configuration.asset.application.CustomerAssets;
import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.platform.workflow.domain.ReporterAction;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.CustomerRequestFilter;
import com.example.backend.servicedesk.request.domain.CustomerRequestPage;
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
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class RequestPortal {

    private final ItServiceAdministration itServices;
    private final ServiceRequests requests;
    private final RequestActivities activities;
    private final ReporterReplies replies;
    private final RequestLocks locks;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;
    private final Organizations organizations;
    private final ItServiceWorkflows workflows;
    private final PendingAttachments attachments;
    private final ItServiceReach reach;
    private final CustomerAssets customerAssets;
    private final Assets assets;
    private final RequestAssets assetLinks;
    private final ItServiceHandlers handlers;

    public RequestPortal(
            ItServiceAdministration itServices,
            ServiceRequests requests,
            RequestActivities activities,
            ReporterReplies replies,
            RequestLocks locks,
            StatusChanges statusChanges,
            ApplicationEventPublisher events,
            Organizations organizations,
            ItServiceWorkflows workflows,
            PendingAttachments attachments,
            ItServiceReach reach,
            CustomerAssets customerAssets,
            Assets assets,
            RequestAssets assetLinks,
            ItServiceHandlers handlers) {
        this.itServices = itServices;
        this.requests = requests;
        this.activities = activities;
        this.replies = replies;
        this.locks = locks;
        this.statusChanges = statusChanges;
        this.events = events;
        this.organizations = organizations;
        this.workflows = workflows;
        this.attachments = attachments;
        this.reach = reach;
        this.customerAssets = customerAssets;
        this.assets = assets;
        this.assetLinks = assetLinks;
        this.handlers = handlers;
    }

    @Transactional
    public ServiceRequest submit(
            User reporter,
            ItServiceKey itServiceKey,
            RequestTypeId typeId,
            String summary,
            String details,
            Map<FieldId, String> values,
            @Nullable UUID sharedWith,
            List<AttachmentId> attachmentIds,
            Set<AssetId> assetIds) {
        RequestType type = itServices.getRequestTypeFor(reporter, itServiceKey, typeId);
        if (!type.acceptsReporter(reporter)) {
            throw new ForbiddenException(
                    "staff raise only problems and changes themselves; submit inquiries on behalf of the customer");
        }
        if (assetIds.size() > AssetLinks.MAX_ASSETS) {
            throw new InvalidInputException("a request uses at most " + AssetLinks.MAX_ASSETS + " assets");
        }
        if (!customerAssets.idsOfMine(reporter).containsAll(assetIds)) {
            throw new InvalidInputException("some of the assets are not the reporter's");
        }
        List<Attachment> files = attachments.claim(reporter, attachmentIds);
        RequestContent content = RequestContent.fill(type, summary, details, values);
        CustomerScope target = sharingTarget(reporter, itServiceKey, sharedWith);
        ServiceRequest submitted =
                requests.open(itServices.getItService(itServiceKey), type, content, reporter.id(), target);
        attachments.attachToRequest(submitted.id(), files);
        assetLinks.replace(submitted.id(), assetIds);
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
        requests.share(request.id(), sharingTarget(reporter, key.itService(), sharedWith));
        return get(reporter, key);
    }

    private @Nullable CustomerScope sharingTarget(User reporter, ItServiceKey itService, @Nullable UUID sharedWith) {
        if (sharedWith == null) {
            return null;
        }
        return reach.sharable(reporter, itService, sharedWith)
                .orElseThrow(() -> new InvalidInputException(
                        "a request can be shared only with an organization or a company of the reporter that the"
                                + " itService serves"));
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> listMine(User customer) {
        return requests.findVisibleToCustomer(customer.id());
    }

    @Transactional(readOnly = true)
    public CustomerRequestPage findMine(User customer, CustomerRequestFilter filter) {
        return requests.findForCustomer(customer.id(), filter);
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
        if (viewer.role() == Role.AGENT && handlers.closedTo(viewer.id()).contains(key.itService())) {
            return Optional.empty();
        }
        return requests.findByKey(key)
                .filter(request -> request.isVisibleTo(viewer, organizations.membershipsOf(viewer.id())));
    }

    @Transactional(readOnly = true)
    public List<Asset> assetsOf(User viewer, RequestKey key) {
        ServiceRequest request = get(viewer, key);
        Set<AssetId> mine = customerAssets.idsOfMine(viewer);
        return assets.findByIds(assetLinks.findAssetsOf(request.id())).stream()
                .filter(asset -> mine.contains(asset.id()))
                .toList();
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
                request, Actor.of(reporter), workflows.find(key.itService()).resolution());
        return get(reporter, key);
    }

    @Transactional
    public ServiceRequest reopen(User reporter, RequestKey key) {
        ServiceRequest request = ownRequest(reporter, key, ReporterAction.REOPEN);
        statusChanges.move(
                request, Actor.of(reporter), workflows.find(key.itService()).initialStatus());
        return get(reporter, key);
    }

    private ServiceRequest ownRequest(User reporter, RequestKey key, ReporterAction action) {
        ServiceRequest request = locks.lock(get(reporter, key).key());
        if (!request.mayTake(reporter, action)) {
            throw new ForbiddenException("only the reporter can do this on " + key.value());
        }
        if (!request.status().category().reporterActions().contains(action)) {
            throw new InvalidInputException("a " + request.status().name() + " request does not allow " + action);
        }
        return request;
    }
}
