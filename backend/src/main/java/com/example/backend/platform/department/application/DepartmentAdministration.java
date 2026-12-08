package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.department.domain.DepartmentDraft;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.department.domain.PortalUrl;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class DepartmentAdministration {

    private final Departments departments;
    private final DepartmentCalendars calendars;
    private final Users users;
    private final ApplicationEventPublisher events;
    private final DepartmentLeads leads;

    public DepartmentAdministration(
            Departments departments,
            DepartmentCalendars calendars,
            Users users,
            ApplicationEventPublisher events,
            DepartmentLeads leads) {
        this.leads = leads;
        this.departments = departments;
        this.calendars = calendars;
        this.users = users;
        this.events = events;
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public List<Department> list() {
        return departments.findAll();
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public Department get(DepartmentId id) {
        return departments.findById(id).orElseThrow(() -> new NotFoundException("no department " + id.value()));
    }

    @Transactional
    public Department create(DepartmentDraft draft, User actor) {
        staffOnly(draft);
        Department created = departments.insert(draft);
        calendars.save(created.id(), BusinessCalendar.standard());
        publish(actor, created.name(), DepartmentChanged.Kind.CREATED, changes(null, created));
        return created;
    }

    @StaffOnly
    @Transactional
    public Department change(DepartmentId id, DepartmentDraft draft, User actor) {
        Department before = get(id);
        if (actor.role() != Role.ADMIN) {
            if (!before.isLedBy(actor.id())) {
                throw new ForbiddenException("only admins and leads of " + before.name() + " can change it");
            }
            if (!before.name().equals(draft.name())) {
                throw new ForbiddenException("only admins can rename a department");
            }
        }
        staffOnly(draft);
        if (before.administersSystem()) {
            administrable(draft);
        }
        Department after = departments.update(id, draft);
        List<SettingChange> changes = changes(before, after);
        if (!changes.isEmpty()) {
            publish(actor, after.name(), DepartmentChanged.Kind.CHANGED, changes);
        }
        return after;
    }

    @Transactional
    public void delete(DepartmentId id, User actor) {
        Department department = get(id);
        if (department.administersSystem()) {
            throw new ConflictException("the system department cannot be deleted");
        }
        departments.delete(id);
        publish(actor, department.name(), DepartmentChanged.Kind.DELETED, List.of());
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public BusinessCalendar getCalendar(DepartmentId id) {
        return calendars.find(get(id).id());
    }

    @StaffOnly
    @Transactional
    public BusinessCalendar updateCalendar(DepartmentId id, BusinessCalendar calendar, User actor) {
        leads.check(actor, id);
        Department department = get(id);
        BusinessCalendar current = calendars.find(id);
        calendars.save(id, calendar);
        if (!current.equals(calendar)) {
            publish(
                    actor,
                    department.name(),
                    DepartmentChanged.Kind.CALENDAR_CHANGED,
                    SettingChange.differences(
                            new SettingChange(
                                    "zone",
                                    current.zone().getId(),
                                    calendar.zone().getId()),
                            new SettingChange(
                                    "holidays",
                                    String.valueOf(current.holidays().size()),
                                    String.valueOf(calendar.holidays().size()))));
        }
        return calendar;
    }

    private static void administrable(DepartmentDraft draft) {
        if (draft.members().containsValue(DepartmentRole.CONTRACT)) {
            throw new InvalidInputException("the system department has only admins and regular members");
        }
        if (!draft.members().containsValue(DepartmentRole.LEAD)) {
            throw new InvalidInputException("the system department needs at least one admin");
        }
    }

    private void staffOnly(DepartmentDraft draft) {
        for (UserId member : draft.members().keySet()) {
            if (users.findById(member).filter(user -> user.role().isStaff()).isEmpty()) {
                throw new InvalidInputException("only agents and admins can belong to a department");
            }
        }
    }

    private static List<SettingChange> changes(@Nullable Department before, Department after) {
        return SettingChange.differences(
                new SettingChange("name", before == null ? "" : before.name(), after.name()),
                new SettingChange("departmentPortalUrl", before == null ? "" : portalUrlOf(before), portalUrlOf(after)),
                members("departmentLeads", DepartmentRole.LEAD, before, after),
                members("departmentRegulars", DepartmentRole.REGULAR, before, after),
                members("departmentContractors", DepartmentRole.CONTRACT, before, after));
    }

    private static String portalUrlOf(Department department) {
        PortalUrl portalUrl = department.portalUrl();
        return portalUrl == null ? "" : portalUrl.value();
    }

    private static SettingChange members(
            String field, DepartmentRole role, @Nullable Department before, Department after) {
        return new SettingChange(field, before == null ? "" : names(before, role), names(after, role));
    }

    private static String names(Department department, DepartmentRole role) {
        return department.members().stream()
                .filter(member -> member.role() == role)
                .map(member -> member.person().displayName())
                .collect(Collectors.joining("、"));
    }

    private void publish(User actor, String department, DepartmentChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new DepartmentChanged(actor, department, kind, changes));
    }
}
