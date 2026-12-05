package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.department.domain.DepartmentDraft;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DepartmentRole;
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
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class DepartmentAdministration {

    private final Departments departments;
    private final Users users;
    private final ApplicationEventPublisher events;

    public DepartmentAdministration(Departments departments, Users users, ApplicationEventPublisher events) {
        this.departments = departments;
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
        if (before.administersSystem()) {
            Set<UserId> leadsBefore = leads(before);
            Set<UserId> leadsAfter = leads(after);
            users.changeRoles(without(leadsAfter, leadsBefore), Role.ADMIN);
            users.changeRoles(without(leadsBefore, leadsAfter), Role.AGENT);
        }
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

    private static void administrable(DepartmentDraft draft) {
        if (draft.members().containsValue(DepartmentRole.CONTRACT)) {
            throw new InvalidInputException("the system department has only admins and regular members");
        }
        if (!draft.members().containsValue(DepartmentRole.LEAD)) {
            throw new InvalidInputException("the system department needs at least one admin");
        }
    }

    private static Set<UserId> without(Set<UserId> all, Set<UserId> removed) {
        return all.stream().filter(user -> !removed.contains(user)).collect(Collectors.toSet());
    }

    private static Set<UserId> leads(Department department) {
        return department.members().stream()
                .filter(member -> member.role() == DepartmentRole.LEAD)
                .map(member -> member.person().id())
                .collect(Collectors.toSet());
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
                members("departmentLeads", DepartmentRole.LEAD, before, after),
                members("departmentRegulars", DepartmentRole.REGULAR, before, after),
                members("departmentContractors", DepartmentRole.CONTRACT, before, after));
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
