package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.EmailChannel;
import com.example.backend.platform.supportdesk.domain.FieldDraft;
import com.example.backend.platform.supportdesk.domain.FieldId;
import com.example.backend.platform.supportdesk.domain.FormField;
import com.example.backend.platform.supportdesk.domain.MailRoute;
import com.example.backend.platform.supportdesk.domain.PortalLook;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeDraft;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskCreated;
import com.example.backend.platform.supportdesk.domain.SupportDeskDetails;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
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
public class SupportDeskAdministration {

    private final SupportDesks supportDesks;
    private final RequestTypes requestTypes;
    private final BusinessCalendars calendars;
    private final EmailChannels emailChannels;
    private final RequestWebhooks webhooks;
    private final PortalAudiences audiences;
    private final AgentScope scope;
    private final Departments departments;
    private final ApplicationEventPublisher events;

    public SupportDeskAdministration(
            SupportDesks supportDesks,
            RequestTypes requestTypes,
            BusinessCalendars calendars,
            EmailChannels emailChannels,
            RequestWebhooks webhooks,
            PortalAudiences audiences,
            AgentScope scope,
            Departments departments,
            ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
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
    public List<SupportDesk> listSupportDesksFor(User viewer) {
        List<SupportDesk> all = supportDesks.findAll();
        if (viewer.role().isStaff()) {
            Set<SupportDeskKey> closed = scope.closedTo(viewer);
            return all.stream()
                    .filter(supportDesk -> !closed.contains(supportDesk.key()))
                    .toList();
        }
        Set<SupportDeskId> admitted = audiences.admitting(viewer.id());
        return all.stream()
                .filter(supportDesk -> admitted.contains(supportDesk.id()))
                .toList();
    }

    @Transactional(readOnly = true)
    public SupportDesk getSupportDesk(SupportDeskKey key) {
        return supportDesks.findByKey(key).orElseThrow(() -> noSupportDesk(key));
    }

    @Transactional(readOnly = true)
    public SupportDesk getSupportDeskFor(User viewer, SupportDeskKey key) {
        SupportDesk supportDesk = getSupportDesk(key);
        if (!viewer.role().isStaff() && !audiences.admitting(viewer.id()).contains(supportDesk.id())) {
            throw noSupportDesk(key);
        }
        return supportDesk;
    }

    private static NotFoundException noSupportDesk(SupportDeskKey key) {
        return new NotFoundException("no supportDesk " + key.value());
    }

    @AdminOnly
    @Transactional
    public SupportDesk createSupportDesk(SupportDeskKey key, SupportDeskDetails details, User actor) {
        var _ = department(details.department());
        SupportDesk created = supportDesks.insert(key, details);
        calendars.save(created.id(), BusinessCalendar.standard());
        events.publishEvent(new SupportDeskCreated(created, actor));
        return created;
    }

    @AdminOnly
    @Transactional
    public SupportDesk updateSupportDesk(SupportDeskKey key, SupportDeskDetails details, User actor) {
        SupportDesk current = getSupportDesk(key);
        Department department = department(details.department());
        SupportDesk updated = current.withDetails(details);
        supportDesks.update(updated);
        recordSupportDeskChanges(
                actor,
                key,
                SupportDeskSetting.DETAILS,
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
    public SupportDesk updatePortal(SupportDeskKey key, PortalLook portal, User actor) {
        SupportDesk current = getSupportDesk(key);
        SupportDesk updated = current.withPortal(portal);
        supportDesks.update(updated);
        recordSupportDeskChanges(
                actor,
                key,
                SupportDeskSetting.PORTAL,
                SettingChange.differences(
                        new SettingChange("greeting", current.portal().greeting(), portal.greeting()),
                        new SettingChange(
                                "color",
                                current.portal().color().name(),
                                portal.color().name())));
        return updated;
    }

    private void recordSupportDeskChanges(
            User actor, SupportDeskKey key, SupportDeskSetting setting, List<SettingChange> changes) {
        if (!changes.isEmpty()) {
            events.publishEvent(new SupportDeskSettingChanged(actor, key, setting, null, changes));
        }
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public BusinessCalendar getCalendar(SupportDeskKey key) {
        return calendars.find(getSupportDesk(key).id());
    }

    @AdminOnly
    @Transactional
    public BusinessCalendar updateCalendar(SupportDeskKey key, BusinessCalendar calendar, User actor) {
        SupportDeskId supportDesk = getSupportDesk(key).id();
        BusinessCalendar current = calendars.find(supportDesk);
        calendars.save(supportDesk, calendar);
        if (!current.equals(calendar)) {
            events.publishEvent(new SupportDeskSettingChanged(
                    actor,
                    key,
                    SupportDeskSetting.CALENDAR,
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
    public List<RequestType> listRequestTypes(SupportDeskKey key) {
        return requestTypes.findBySupportDesk(getSupportDesk(key).id());
    }

    @Transactional(readOnly = true)
    public List<RequestType> listRequestTypesFor(User viewer, SupportDeskKey key) {
        SupportDesk supportDesk = getSupportDeskFor(viewer, key);
        Set<RequestTypeId> withheld = withheldFrom(viewer, supportDesk);
        return requestTypes.findBySupportDesk(supportDesk.id()).stream()
                .filter(type -> type.isOfferedTo(viewer) && !withheld.contains(type.id()))
                .toList();
    }

    private Set<RequestTypeId> withheldFrom(User viewer, SupportDesk supportDesk) {
        return viewer.role().isStaff() ? Set.of() : audiences.withheldFrom(viewer.id(), supportDesk.id());
    }

    @Transactional(readOnly = true)
    public RequestType getRequestType(SupportDeskKey key, RequestTypeId id) {
        return requestTypes.find(getSupportDesk(key).id(), id).orElseThrow(() -> noRequestType(id));
    }

    @Transactional(readOnly = true)
    public RequestType getRequestTypeFor(User viewer, SupportDeskKey key, RequestTypeId id) {
        SupportDesk supportDesk = getSupportDeskFor(viewer, key);
        RequestType type = getRequestType(key, id);
        if (!type.isOfferedTo(viewer) || withheldFrom(viewer, supportDesk).contains(id)) {
            throw noRequestType(id);
        }
        return type;
    }

    private static NotFoundException noRequestType(RequestTypeId id) {
        return new NotFoundException("no request type " + id.value());
    }

    @AdminOnly
    @Transactional
    public RequestType createRequestType(SupportDeskKey key, RequestTypeDraft draft, User actor) {
        if (draft.fields().stream().anyMatch(field -> field.id() != null)) {
            throw new InvalidInputException("a new request type cannot reuse existing fields");
        }
        RequestTypeId id = requestTypes.insert(getSupportDesk(key).id(), draft);
        events.publishEvent(new SupportDeskSettingChanged(
                actor, key, SupportDeskSetting.REQUEST_TYPE_CREATED, draft.name(), List.of()));
        return getRequestType(key, id);
    }

    @AdminOnly
    @Transactional
    public RequestType updateRequestType(SupportDeskKey key, RequestTypeId id, RequestTypeDraft draft, User actor) {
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
            events.publishEvent(new SupportDeskSettingChanged(
                    actor,
                    key,
                    SupportDeskSetting.REQUEST_TYPE_CHANGED,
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
    public void deleteRequestType(SupportDeskKey key, RequestTypeId id, User actor) {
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
        events.publishEvent(new SupportDeskSettingChanged(
                actor, key, SupportDeskSetting.REQUEST_TYPE_DELETED, type.name(), List.of()));
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public Optional<EmailChannel> getEmailChannel(SupportDeskKey key) {
        return emailChannels.find(getSupportDesk(key).key());
    }

    @AdminOnly
    @Transactional
    public EmailChannel updateEmailChannel(SupportDeskKey key, EmailChannel channel, User actor) {
        SupportDesk supportDesk = getSupportDesk(key);
        RequestType type = requestTypes
                .find(supportDesk.id(), channel.requestTypeId())
                .orElseThrow(() ->
                        new InvalidInputException("the request type for email does not belong to this supportDesk"));
        Optional<EmailChannel> current = emailChannels.find(key);
        emailChannels.save(supportDesk.id(), channel);
        if (!current.equals(Optional.of(channel))) {
            events.publishEvent(new SupportDeskSettingChanged(
                    actor,
                    key,
                    SupportDeskSetting.EMAIL_CHANNEL_CHANGED,
                    null,
                    SettingChange.differences(
                            new SettingChange(
                                    "address",
                                    current.map(old -> old.address().value()).orElse(""),
                                    channel.address().value()),
                            new SettingChange(
                                    "requestType",
                                    current.flatMap(old -> requestTypes.find(supportDesk.id(), old.requestTypeId()))
                                            .map(RequestType::name)
                                            .orElse(""),
                                    type.name()))));
        }
        return channel;
    }

    @AdminOnly
    @Transactional
    public void deleteEmailChannel(SupportDeskKey key, User actor) {
        SupportDesk supportDesk = getSupportDesk(key);
        emailChannels.find(key).ifPresent(channel -> {
            emailChannels.delete(supportDesk.id());
            events.publishEvent(new SupportDeskSettingChanged(
                    actor,
                    key,
                    SupportDeskSetting.EMAIL_CHANNEL_DELETED,
                    null,
                    List.of(new SettingChange("address", channel.address().value(), ""))));
        });
    }

    @MailGatewayOnly
    @Transactional(readOnly = true)
    public Optional<MailRoute> routeFor(Collection<EmailAddress> recipients) {
        return emailChannels.findSupportDeskReceiving(recipients).flatMap(key -> {
            SupportDesk supportDesk = getSupportDesk(key);
            return emailChannels
                    .find(key)
                    .flatMap(channel -> requestTypes.find(supportDesk.id(), channel.requestTypeId()))
                    .map(type -> new MailRoute(supportDesk, type));
        });
    }
}
