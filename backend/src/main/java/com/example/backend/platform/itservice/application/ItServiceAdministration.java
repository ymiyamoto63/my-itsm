package com.example.backend.platform.itservice.application;

import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.BusinessCalendar;
import com.example.backend.platform.itservice.domain.EmailChannel;
import com.example.backend.platform.itservice.domain.FieldDraft;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.FormField;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceCreated;
import com.example.backend.platform.itservice.domain.ItServiceDetails;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.itservice.domain.MailRoute;
import com.example.backend.platform.itservice.domain.PortalLook;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeDraft;
import com.example.backend.platform.itservice.domain.RequestTypeId;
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
public class ItServiceAdministration {

    private final ItServices itServices;
    private final RequestTypes requestTypes;
    private final BusinessCalendars calendars;
    private final EmailChannels emailChannels;
    private final RequestWebhooks webhooks;
    private final PortalAudiences audiences;
    private final AgentScope scope;
    private final Departments departments;
    private final ApplicationEventPublisher events;

    public ItServiceAdministration(
            ItServices itServices,
            RequestTypes requestTypes,
            BusinessCalendars calendars,
            EmailChannels emailChannels,
            RequestWebhooks webhooks,
            PortalAudiences audiences,
            AgentScope scope,
            Departments departments,
            ApplicationEventPublisher events) {
        this.itServices = itServices;
        this.requestTypes = requestTypes;
        this.calendars = calendars;
        this.emailChannels = emailChannels;
        this.webhooks = webhooks;
        this.audiences = audiences;
        this.scope = scope;
        this.departments = departments;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ItService> listItServicesFor(User viewer) {
        List<ItService> all = itServices.findAll();
        if (viewer.role().isStaff()) {
            Set<ItServiceKey> closed = scope.closedTo(viewer);
            return all.stream()
                    .filter(itService -> !closed.contains(itService.key()))
                    .toList();
        }
        Set<ItServiceId> admitted = audiences.admitting(viewer.id());
        return all.stream()
                .filter(itService -> admitted.contains(itService.id()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ItService getItService(ItServiceKey key) {
        return itServices.findByKey(key).orElseThrow(() -> noItService(key));
    }

    @Transactional(readOnly = true)
    public ItService getItServiceFor(User viewer, ItServiceKey key) {
        ItService itService = getItService(key);
        if (!viewer.role().isStaff() && !audiences.admitting(viewer.id()).contains(itService.id())) {
            throw noItService(key);
        }
        return itService;
    }

    private static NotFoundException noItService(ItServiceKey key) {
        return new NotFoundException("no itService " + key.value());
    }

    @AdminOnly
    @Transactional
    public ItService createItService(ItServiceKey key, ItServiceDetails details, User actor) {
        var _ = department(details.department());
        ItService created = itServices.insert(key, details);
        calendars.save(created.id(), BusinessCalendar.standard());
        events.publishEvent(new ItServiceCreated(created, actor));
        return created;
    }

    @AdminOnly
    @Transactional
    public ItService updateItService(ItServiceKey key, ItServiceDetails details, User actor) {
        ItService current = getItService(key);
        Department department = department(details.department());
        ItService updated = current.withDetails(details);
        itServices.update(updated);
        recordItServiceChanges(
                actor,
                key,
                ItServiceSetting.DETAILS,
                SettingChange.differences(
                        new SettingChange("name", current.details().name(), details.name()),
                        new SettingChange("description", current.details().description(), details.description()),
                        new SettingChange(
                                "department",
                                department(current.details().department()).name(),
                                department.name())));
        return updated;
    }

    private Department department(DepartmentId id) {
        return departments.findById(id).orElseThrow(() -> new InvalidInputException("no department " + id.value()));
    }

    @AdminOnly
    @Transactional
    public ItService updatePortal(ItServiceKey key, PortalLook portal, User actor) {
        ItService current = getItService(key);
        ItService updated = current.withPortal(portal);
        itServices.update(updated);
        recordItServiceChanges(
                actor,
                key,
                ItServiceSetting.PORTAL,
                SettingChange.differences(
                        new SettingChange("greeting", current.portal().greeting(), portal.greeting()),
                        new SettingChange(
                                "color",
                                current.portal().color().name(),
                                portal.color().name())));
        return updated;
    }

    private void recordItServiceChanges(
            User actor, ItServiceKey key, ItServiceSetting setting, List<SettingChange> changes) {
        if (!changes.isEmpty()) {
            events.publishEvent(new ItServiceSettingChanged(actor, key, setting, null, changes));
        }
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public BusinessCalendar getCalendar(ItServiceKey key) {
        return calendars.find(getItService(key).id());
    }

    @AdminOnly
    @Transactional
    public BusinessCalendar updateCalendar(ItServiceKey key, BusinessCalendar calendar, User actor) {
        ItServiceId itService = getItService(key).id();
        BusinessCalendar current = calendars.find(itService);
        calendars.save(itService, calendar);
        if (!current.equals(calendar)) {
            events.publishEvent(new ItServiceSettingChanged(
                    actor,
                    key,
                    ItServiceSetting.CALENDAR,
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
    public List<RequestType> listRequestTypes(ItServiceKey key) {
        return requestTypes.findByItService(getItService(key).id());
    }

    @Transactional(readOnly = true)
    public List<RequestType> listRequestTypesFor(User viewer, ItServiceKey key) {
        ItService itService = getItServiceFor(viewer, key);
        Set<RequestTypeId> withheld = withheldFrom(viewer, itService);
        return requestTypes.findByItService(itService.id()).stream()
                .filter(type -> type.isOfferedTo(viewer) && !withheld.contains(type.id()))
                .toList();
    }

    private Set<RequestTypeId> withheldFrom(User viewer, ItService itService) {
        return viewer.role().isStaff() ? Set.of() : audiences.withheldFrom(viewer.id(), itService.id());
    }

    @Transactional(readOnly = true)
    public RequestType getRequestType(ItServiceKey key, RequestTypeId id) {
        return requestTypes.find(getItService(key).id(), id).orElseThrow(() -> noRequestType(id));
    }

    @Transactional(readOnly = true)
    public RequestType getRequestTypeFor(User viewer, ItServiceKey key, RequestTypeId id) {
        ItService itService = getItServiceFor(viewer, key);
        RequestType type = getRequestType(key, id);
        if (!type.isOfferedTo(viewer) || withheldFrom(viewer, itService).contains(id)) {
            throw noRequestType(id);
        }
        return type;
    }

    private static NotFoundException noRequestType(RequestTypeId id) {
        return new NotFoundException("no request type " + id.value());
    }

    @AdminOnly
    @Transactional
    public RequestType createRequestType(ItServiceKey key, RequestTypeDraft draft, User actor) {
        if (draft.fields().stream().anyMatch(field -> field.id() != null)) {
            throw new InvalidInputException("a new request type cannot reuse existing fields");
        }
        RequestTypeId id = requestTypes.insert(getItService(key).id(), draft);
        events.publishEvent(new ItServiceSettingChanged(
                actor, key, ItServiceSetting.REQUEST_TYPE_CREATED, draft.name(), List.of()));
        return getRequestType(key, id);
    }

    @AdminOnly
    @Transactional
    public RequestType updateRequestType(ItServiceKey key, RequestTypeId id, RequestTypeDraft draft, User actor) {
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
            events.publishEvent(new ItServiceSettingChanged(
                    actor,
                    key,
                    ItServiceSetting.REQUEST_TYPE_CHANGED,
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
    public void deleteRequestType(ItServiceKey key, RequestTypeId id, User actor) {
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
                new ItServiceSettingChanged(actor, key, ItServiceSetting.REQUEST_TYPE_DELETED, type.name(), List.of()));
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public Optional<EmailChannel> getEmailChannel(ItServiceKey key) {
        return emailChannels.find(getItService(key).key());
    }

    @AdminOnly
    @Transactional
    public EmailChannel updateEmailChannel(ItServiceKey key, EmailChannel channel, User actor) {
        ItService itService = getItService(key);
        RequestType type = requestTypes
                .find(itService.id(), channel.requestTypeId())
                .orElseThrow(() ->
                        new InvalidInputException("the request type for email does not belong to this itService"));
        Optional<EmailChannel> current = emailChannels.find(key);
        emailChannels.save(itService.id(), channel);
        if (!current.equals(Optional.of(channel))) {
            events.publishEvent(new ItServiceSettingChanged(
                    actor,
                    key,
                    ItServiceSetting.EMAIL_CHANNEL_CHANGED,
                    null,
                    SettingChange.differences(
                            new SettingChange(
                                    "address",
                                    current.map(old -> old.address().value()).orElse(""),
                                    channel.address().value()),
                            new SettingChange(
                                    "requestType",
                                    current.flatMap(old -> requestTypes.find(itService.id(), old.requestTypeId()))
                                            .map(RequestType::name)
                                            .orElse(""),
                                    type.name()))));
        }
        return channel;
    }

    @AdminOnly
    @Transactional
    public void deleteEmailChannel(ItServiceKey key, User actor) {
        ItService itService = getItService(key);
        emailChannels.find(key).ifPresent(channel -> {
            emailChannels.delete(itService.id());
            events.publishEvent(new ItServiceSettingChanged(
                    actor,
                    key,
                    ItServiceSetting.EMAIL_CHANNEL_DELETED,
                    null,
                    List.of(new SettingChange("address", channel.address().value(), ""))));
        });
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public Optional<MailRoute> routeFor(Collection<EmailAddress> recipients) {
        return emailChannels.findItServiceReceiving(recipients).flatMap(key -> {
            ItService itService = getItService(key);
            return emailChannels
                    .find(key)
                    .flatMap(channel -> requestTypes.find(itService.id(), channel.requestTypeId()))
                    .map(type -> new MailRoute(itService, type));
        });
    }
}
