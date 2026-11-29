package com.example.backend.project.application;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.User;
import com.example.backend.project.domain.BusinessCalendar;
import com.example.backend.project.domain.EmailChannel;
import com.example.backend.project.domain.FieldDraft;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.FormField;
import com.example.backend.project.domain.MailRoute;
import com.example.backend.project.domain.PortalLook;
import com.example.backend.project.domain.ProjectCreated;
import com.example.backend.project.domain.ProjectDetails;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeDraft;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.project.domain.ServiceProject;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ProjectAdministration {

    private final ServiceProjects projects;
    private final RequestTypes requestTypes;
    private final BusinessCalendars calendars;
    private final EmailChannels emailChannels;
    private final ApplicationEventPublisher events;

    public ProjectAdministration(
            ServiceProjects projects,
            RequestTypes requestTypes,
            BusinessCalendars calendars,
            EmailChannels emailChannels,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.requestTypes = requestTypes;
        this.calendars = calendars;
        this.emailChannels = emailChannels;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ServiceProject> listProjects() {
        return projects.findAll();
    }

    @Transactional(readOnly = true)
    public ServiceProject getProject(ProjectKey key) {
        return projects.findByKey(key).orElseThrow(() -> new NotFoundException("no project " + key.value()));
    }

    @AdminOnly
    @Transactional
    public ServiceProject createProject(ProjectKey key, ProjectDetails details) {
        ServiceProject created = projects.insert(key, details);
        calendars.save(created.id(), BusinessCalendar.standard());
        events.publishEvent(new ProjectCreated(created.id()));
        return created;
    }

    @AdminOnly
    @Transactional
    public ServiceProject updateProject(ProjectKey key, ProjectDetails details) {
        ServiceProject updated = getProject(key).withDetails(details);
        projects.update(updated);
        return updated;
    }

    @AdminOnly
    @Transactional
    public ServiceProject updatePortal(ProjectKey key, PortalLook portal) {
        ServiceProject updated = getProject(key).withPortal(portal);
        projects.update(updated);
        return updated;
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public BusinessCalendar getCalendar(ProjectKey key) {
        return calendars.find(getProject(key).id());
    }

    @AdminOnly
    @Transactional
    public BusinessCalendar updateCalendar(ProjectKey key, BusinessCalendar calendar) {
        calendars.save(getProject(key).id(), calendar);
        return calendar;
    }

    @Transactional(readOnly = true)
    public List<RequestType> listRequestTypes(ProjectKey key) {
        return requestTypes.findByProject(getProject(key).id());
    }

    @Transactional(readOnly = true)
    public List<RequestType> listRequestTypesFor(User viewer, ProjectKey key) {
        return listRequestTypes(key).stream()
                .filter(type -> type.isOfferedTo(viewer))
                .toList();
    }

    @Transactional(readOnly = true)
    public RequestType getRequestType(ProjectKey key, RequestTypeId id) {
        return requestTypes.find(getProject(key).id(), id).orElseThrow(() -> noRequestType(id));
    }

    @Transactional(readOnly = true)
    public RequestType getRequestTypeFor(User viewer, ProjectKey key, RequestTypeId id) {
        RequestType type = getRequestType(key, id);
        if (!type.isOfferedTo(viewer)) {
            throw noRequestType(id);
        }
        return type;
    }

    private static NotFoundException noRequestType(RequestTypeId id) {
        return new NotFoundException("no request type " + id.value());
    }

    @AdminOnly
    @Transactional
    public RequestType createRequestType(ProjectKey key, RequestTypeDraft draft) {
        if (draft.fields().stream().anyMatch(field -> field.id() != null)) {
            throw new InvalidInputException("a new request type cannot reuse existing fields");
        }
        RequestTypeId id = requestTypes.insert(getProject(key).id(), draft);
        return getRequestType(key, id);
    }

    @AdminOnly
    @Transactional
    public RequestType updateRequestType(ProjectKey key, RequestTypeId id, RequestTypeDraft draft) {
        Set<FieldId> current =
                getRequestType(key, id).fields().stream().map(FormField::id).collect(Collectors.toSet());
        boolean refersToForeignField = draft.fields().stream()
                .map(FieldDraft::id)
                .filter(Objects::nonNull)
                .anyMatch(fieldId -> !current.contains(fieldId));
        if (refersToForeignField) {
            throw new InvalidInputException("a field does not belong to this request type");
        }
        requestTypes.update(id, draft);
        return getRequestType(key, id);
    }

    @AdminOnly
    @Transactional
    public void deleteRequestType(ProjectKey key, RequestTypeId id) {
        RequestType type = getRequestType(key, id);
        if (emailChannels
                .find(key)
                .filter(channel -> channel.requestTypeId().equals(id))
                .isPresent()) {
            throw new ConflictException("request type " + type.name() + " receives email, so it cannot be deleted");
        }
        requestTypes.delete(type.id());
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public Optional<EmailChannel> getEmailChannel(ProjectKey key) {
        return emailChannels.find(getProject(key).key());
    }

    @AdminOnly
    @Transactional
    public EmailChannel updateEmailChannel(ProjectKey key, EmailChannel channel) {
        ServiceProject project = getProject(key);
        if (requestTypes.find(project.id(), channel.requestTypeId()).isEmpty()) {
            throw new InvalidInputException("the request type for email does not belong to this project");
        }
        emailChannels.save(project.id(), channel);
        return channel;
    }

    @AdminOnly
    @Transactional
    public void deleteEmailChannel(ProjectKey key) {
        emailChannels.delete(getProject(key).id());
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public Optional<MailRoute> routeFor(Collection<EmailAddress> recipients) {
        return emailChannels.findProjectReceiving(recipients).flatMap(key -> {
            ServiceProject project = getProject(key);
            return emailChannels
                    .find(key)
                    .flatMap(channel -> requestTypes.find(project.id(), channel.requestTypeId()))
                    .map(type -> new MailRoute(project, type));
        });
    }
}
