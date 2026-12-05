package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.department.domain.DepartmentDraft;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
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

    @Transactional
    public Department change(DepartmentId id, DepartmentDraft draft, User actor) {
        Department before = get(id);
        staffOnly(draft);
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
        departments.delete(id);
        publish(actor, department.name(), DepartmentChanged.Kind.DELETED, List.of());
    }

    private void staffOnly(DepartmentDraft draft) {
        for (UserId member : draft.members()) {
            if (users.findById(member).filter(user -> user.role().isStaff()).isEmpty()) {
                throw new InvalidInputException("only agents and admins can belong to a department");
            }
        }
    }

    private static List<SettingChange> changes(@Nullable Department before, Department after) {
        return SettingChange.differences(
                new SettingChange("name", before == null ? "" : before.name(), after.name()),
                new SettingChange("departmentHead", before == null ? "" : head(before), head(after)),
                new SettingChange("departmentMembers", before == null ? "" : names(before), names(after)));
    }

    private static String head(Department department) {
        Participant head = department.head();
        return head == null ? "" : head.displayName();
    }

    private static String names(Department department) {
        return department.members().stream().map(Participant::displayName).collect(Collectors.joining("、"));
    }

    private void publish(User actor, String department, DepartmentChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new DepartmentChanged(actor, department, kind, changes));
    }
}
