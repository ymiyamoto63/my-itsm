package com.example.backend.servicedesk.link.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.servicedesk.link.domain.LinkKind;
import com.example.backend.servicedesk.link.domain.RequestLink;
import com.example.backend.servicedesk.link.domain.RequestLinkId;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.StatusChanges;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestLinking {

    private final RequestChanges changes;
    private final RequestLinks links;
    private final StatusChanges statusChanges;
    private final ItServiceWorkflows workflows;
    private final AgentScope scope;
    private final Users users;
    private final Organizations organizations;

    public RequestLinking(
            RequestChanges changes,
            RequestLinks links,
            StatusChanges statusChanges,
            ItServiceWorkflows workflows,
            AgentScope scope,
            Users users,
            Organizations organizations) {
        this.changes = changes;
        this.links = links;
        this.statusChanges = statusChanges;
        this.workflows = workflows;
        this.scope = scope;
        this.users = users;
        this.organizations = organizations;
    }

    @Transactional(readOnly = true)
    public List<RequestLink> linksOf(User viewer, RequestKey key) {
        return linksSeenBy(viewer, changes.get(key));
    }

    @Transactional
    public List<RequestLink> link(
            User actor, RequestKey key, LinkKind kind, RequestKey otherKey, boolean closeAsDuplicate) {
        ServiceRequest request = changes.get(key);
        if (!scope.handles(actor, otherKey.itService())) {
            throw new NotFoundException("no request " + otherKey.value());
        }
        ServiceRequest other = changes.get(otherKey);
        if (request.id().equals(other.id())) {
            throw new InvalidInputException("a request cannot be linked to itself");
        }
        if (closeAsDuplicate && kind != LinkKind.DUPLICATES) {
            throw new InvalidInputException("only a duplicate is closed by a link");
        }
        if (!kind.fits(request.workCategory(), other.workCategory())) {
            throw new InvalidInputException(
                    kind + " does not link " + request.workCategory() + " to " + other.workCategory());
        }
        if (closeAsDuplicate) {
            changes.lock(request, other);
            other = changes.get(otherKey);
            if (!other.status().category().isOpen()) {
                throw new ConflictException(otherKey.value() + " is already resolved");
            }
        }
        if (links.linked(request.id(), other.id())) {
            throw new ConflictException(key.value() + " is already linked to " + otherKey.value());
        }
        if (kind.isOnlyOneFromARequest()) {
            links.removeFrom(request.id(), kind);
        }
        links.add(request.id(), other.id(), kind);
        if (closeAsDuplicate) {
            closeInFavourOf(actor, request, other);
        }
        return linksSeenBy(actor, request);
    }

    @Transactional
    public List<RequestLink> unlink(User actor, RequestKey key, RequestLinkId link) {
        ServiceRequest request = changes.get(key);
        if (!links.remove(request.id(), link)) {
            throw new NotFoundException("no link " + link.value() + " on " + key.value());
        }
        return linksSeenBy(actor, request);
    }

    private List<RequestLink> linksSeenBy(User viewer, ServiceRequest request) {
        Set<ItServiceKey> closed = scope.closedTo(viewer);
        return links.findFor(request.id()).stream()
                .filter(link -> !closed.contains(link.other().key().itService()))
                .toList();
    }

    private void closeInFavourOf(User actor, ServiceRequest duplicate, ServiceRequest original) {
        changes.comment(
                duplicate.key(),
                Actor.of(actor),
                new ActivityChange.Commented(
                        everyCustomerOfSees(duplicate, original)
                                ? "この依頼は " + original.key().value() + "「"
                                        + original.content().summary() + "」と同じ内容のため、そちらで対応します。"
                                : "この依頼は、別に受け付けた依頼と同じ内容のため、そちらで対応します。",
                        false));
        if (duplicate.status().category().isOpen()) {
            statusChanges.move(
                    changes.get(duplicate.key()),
                    Actor.of(actor),
                    workflows.find(duplicate.key().itService()).resolution());
        }
    }

    private boolean everyCustomerOfSees(ServiceRequest duplicate, ServiceRequest original) {
        CustomerScope sharedWith = duplicate.sharedWith();
        if (sharedWith != null
                && (original.sharedWith() == null
                        || !sharedWith
                                .ref()
                                .equals(Objects.requireNonNull(original.sharedWith())
                                        .ref()))) {
            return false;
        }
        Stream<Participant> approvers = duplicate.approval() == null
                ? Stream.empty()
                : Objects.requireNonNull(duplicate.approval()).approvers().stream();
        return Stream.of(Stream.of(duplicate.reporter()), duplicate.participants().stream(), approvers)
                .flatMap(people -> people)
                .allMatch(person -> users.findById(person.id())
                        .filter(viewer -> original.isVisibleTo(viewer, organizations.membershipsOf(viewer.id())))
                        .isPresent());
    }
}
