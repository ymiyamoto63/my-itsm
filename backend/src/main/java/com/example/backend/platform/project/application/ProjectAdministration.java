package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.domain.BusinessCalendar;
import com.example.backend.platform.project.domain.EmailChannel;
import com.example.backend.platform.project.domain.FieldDraft;
import com.example.backend.platform.project.domain.FieldId;
import com.example.backend.platform.project.domain.FormField;
import com.example.backend.platform.project.domain.MailRoute;
import com.example.backend.platform.project.domain.PortalLook;
import com.example.backend.platform.project.domain.ProjectCreated;
import com.example.backend.platform.project.domain.ProjectDetails;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.RequestTypeDraft;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.MailGatewayOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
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
    private final RequestWebhooks webhooks;
    private final PortalAudiences audiences;
    private final AgentScope scope;
    private final ApplicationEventPublisher events;

    public ProjectAdministration(
            ServiceProjects projects,
            RequestTypes requestTypes,
            BusinessCalendars calendars,
            EmailChannels emailChannels,
            RequestWebhooks webhooks,
            PortalAudiences audiences,
            AgentScope scope,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.requestTypes = requestTypes;
        this.calendars = calendars;
        this.emailChannels = emailChannels;
        this.webhooks = webhooks;
        this.audiences = audiences;
        this.scope = scope;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ServiceProject> listProjectsFor(User viewer) {
        List<ServiceProject> all = projects.findAll();
        if (viewer.role().isStaff()) {
            Set<ProjectKey> closed = scope.closedTo(viewer);
            return all.stream()
                    .filter(project -> !closed.contains(project.key()))
                    .toList();
        }
        Set<ProjectId> admitted = audiences.admitting(viewer.id());
        return all.stream().filter(project -> admitted.contains(project.id())).toList();
    }

    @Transactional(readOnly = true)
    public ServiceProject getProject(ProjectKey key) {
        return projects.findByKey(key).orElseThrow(() -> noProject(key));
    }

    @Transactional(readOnly = true)
    public ServiceProject getProjectFor(User viewer, ProjectKey key) {
        ServiceProject project = getProject(key);
        if (!viewer.role().isStaff() && !audiences.admitting(viewer.id()).contains(project.id())) {
            throw noProject(key);
        }
        return project;
    }

    private static NotFoundException noProject(ProjectKey key) {
        return new NotFoundException("no project " + key.value());
    }

    @AdminOnly
    @Transactional
    public ServiceProject createProject(ProjectKey key, ProjectDetails details, User actor) {
        ServiceProject created = projects.insert(key, details);
        calendars.save(created.id(), BusinessCalendar.standard());
        events.publishEvent(new ProjectCreated(created, actor));
        return created;
    }

    @AdminOnly
    @Transactional
    public ServiceProject updateProject(ProjectKey key, ProjectDetails details, User actor) {
        ServiceProject current = getProject(key);
        ServiceProject updated = current.withDetails(details);
        projects.update(updated);
        recordProjectChanges(
                actor,
                key,
                ProjectSetting.DETAILS,
                SettingChange.differences(
                        new SettingChange("name", current.details().name(), details.name()),
                        new SettingChange("description", current.details().description(), details.description())));
        return updated;
    }

    @AdminOnly
    @Transactional
    public ServiceProject updatePortal(ProjectKey key, PortalLook portal, User actor) {
        ServiceProject current = getProject(key);
        ServiceProject updated = current.withPortal(portal);
        projects.update(updated);
        recordProjectChanges(
                actor,
                key,
                ProjectSetting.PORTAL,
                SettingChange.differences(
                        new SettingChange("greeting", current.portal().greeting(), portal.greeting()),
                        new SettingChange(
                                "color",
                                current.portal().color().name(),
                                portal.color().name())));
        return updated;
    }

    private void recordProjectChanges(User actor, ProjectKey key, ProjectSetting setting, List<SettingChange> changes) {
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectSettingChanged(actor, key, setting, null, changes));
        }
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public BusinessCalendar getCalendar(ProjectKey key) {
        return calendars.find(getProject(key).id());
    }

    @AdminOnly
    @Transactional
    public BusinessCalendar updateCalendar(ProjectKey key, BusinessCalendar calendar, User actor) {
        ProjectId project = getProject(key).id();
        BusinessCalendar current = calendars.find(project);
        calendars.save(project, calendar);
        if (!current.equals(calendar)) {
            events.publishEvent(new ProjectSettingChanged(
                    actor,
                    key,
                    ProjectSetting.CALENDAR,
                    null,
                    SettingChange.differences(
                            new SettingChange(
                                    "zone",
                                    current.zone().getId(),
                                    calendar.zone().getId()),
                            new SettingChange(
                                    "holidays",
                                    String.valueOf(current.holidays().size()),
                                    String.valueOf(calendar.holidays().size())))));
        }
        return calendar;
    }

    @Transactional(readOnly = true)
    public List<RequestType> listRequestTypes(ProjectKey key) {
        return requestTypes.findByProject(getProject(key).id());
    }

    @Transactional(readOnly = true)
    public List<RequestType> listRequestTypesFor(User viewer, ProjectKey key) {
        ServiceProject project = getProjectFor(viewer, key);
        Set<RequestTypeId> withheld = withheldFrom(viewer, project);
        return requestTypes.findByProject(project.id()).stream()
                .filter(type -> type.isOfferedTo(viewer) && !withheld.contains(type.id()))
                .toList();
    }

    private Set<RequestTypeId> withheldFrom(User viewer, ServiceProject project) {
        return viewer.role().isStaff() ? Set.of() : audiences.withheldFrom(viewer.id(), project.id());
    }

    @Transactional(readOnly = true)
    public RequestType getRequestType(ProjectKey key, RequestTypeId id) {
        return requestTypes.find(getProject(key).id(), id).orElseThrow(() -> noRequestType(id));
    }

    @Transactional(readOnly = true)
    public RequestType getRequestTypeFor(User viewer, ProjectKey key, RequestTypeId id) {
        ServiceProject project = getProjectFor(viewer, key);
        RequestType type = getRequestType(key, id);
        if (!type.isOfferedTo(viewer) || withheldFrom(viewer, project).contains(id)) {
            throw noRequestType(id);
        }
        return type;
    }

    private static NotFoundException noRequestType(RequestTypeId id) {
        return new NotFoundException("no request type " + id.value());
    }

    @AdminOnly
    @Transactional
    public RequestType createRequestType(ProjectKey key, RequestTypeDraft draft, User actor) {
        if (draft.fields().stream().anyMatch(field -> field.id() != null)) {
            throw new InvalidInputException("a new request type cannot reuse existing fields");
        }
        RequestTypeId id = requestTypes.insert(getProject(key).id(), draft);
        events.publishEvent(
                new ProjectSettingChanged(actor, key, ProjectSetting.REQUEST_TYPE_CREATED, draft.name(), List.of()));
        return getRequestType(key, id);
    }

    @AdminOnly
    @Transactional
    public RequestType updateRequestType(ProjectKey key, RequestTypeId id, RequestTypeDraft draft, User actor) {
        RequestType before = getRequestType(key, id);
        Set<FieldId> current = before.fields().stream().map(FormField::id).collect(Collectors.toSet());
        boolean refersToForeignField = draft.fields().stream()
                .map(FieldDraft::id)
                .filter(Objects::nonNull)
                .anyMatch(fieldId -> !current.contains(fieldId));
        if (refersToForeignField) {
            throw new InvalidInputException("a field does not belong to this request type");
        }
        requestTypes.update(id, draft);
        RequestType after = getRequestType(key, id);
        if (!before.equals(after)) {
            events.publishEvent(new ProjectSettingChanged(
                    actor,
                    key,
                    ProjectSetting.REQUEST_TYPE_CHANGED,
                    after.name(),
                    SettingChange.differences(
                            new SettingChange("name", before.name(), after.name()),
                            new SettingChange("description", before.description(), after.description()),
                            new SettingChange("group", before.group(), after.group()),
                            new SettingChange(
                                    "workCategory",
                                    before.workCategory().name(),
                                    after.workCategory().name()),
                            new SettingChange("fields", fieldLabels(before), fieldLabels(after)))));
        }
        return after;
    }

    private static String fieldLabels(RequestType type) {
        return type.fields().stream().map(field -> field.definition().label()).collect(Collectors.joining(", "));
    }

    @AdminOnly
    @Transactional
    public void deleteRequestType(ProjectKey key, RequestTypeId id, User actor) {
        RequestType type = getRequestType(key, id);
        if (emailChannels
                .find(key)
                .filter(channel -> channel.requestTypeId().equals(id))
                .isPresent()) {
            throw new ConflictException("request type " + type.name() + " receives email, so it cannot be deleted");
        }
        if (webhooks.usesRequestType(id)) {
            throw new ConflictException("request type " + type.name() + " receives webhooks, so it cannot be deleted");
        }
        requestTypes.delete(type.id());
        events.publishEvent(
                new ProjectSettingChanged(actor, key, ProjectSetting.REQUEST_TYPE_DELETED, type.name(), List.of()));
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public Optional<EmailChannel> getEmailChannel(ProjectKey key) {
        return emailChannels.find(getProject(key).key());
    }

    @AdminOnly
    @Transactional
    public EmailChannel updateEmailChannel(ProjectKey key, EmailChannel channel, User actor) {
        ServiceProject project = getProject(key);
        RequestType type = requestTypes
                .find(project.id(), channel.requestTypeId())
                .orElseThrow(
                        () -> new InvalidInputException("the request type for email does not belong to this project"));
        Optional<EmailChannel> current = emailChannels.find(key);
        emailChannels.save(project.id(), channel);
        if (!current.equals(Optional.of(channel))) {
            events.publishEvent(new ProjectSettingChanged(
                    actor,
                    key,
                    ProjectSetting.EMAIL_CHANNEL_CHANGED,
                    null,
                    SettingChange.differences(
                            new SettingChange(
                                    "address",
                                    current.map(old -> old.address().value()).orElse(""),
                                    channel.address().value()),
                            new SettingChange(
                                    "requestType",
                                    current.flatMap(old -> requestTypes.find(project.id(), old.requestTypeId()))
                                            .map(RequestType::name)
                                            .orElse(""),
                                    type.name()))));
        }
        return channel;
    }

    @AdminOnly
    @Transactional
    public void deleteEmailChannel(ProjectKey key, User actor) {
        ServiceProject project = getProject(key);
        emailChannels.find(key).ifPresent(channel -> {
            emailChannels.delete(project.id());
            events.publishEvent(new ProjectSettingChanged(
                    actor,
                    key,
                    ProjectSetting.EMAIL_CHANNEL_DELETED,
                    null,
                    List.of(new SettingChange("address", channel.address().value(), ""))));
        });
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
