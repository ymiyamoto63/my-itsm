package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.platform.department.application.DepartmentLeads;
import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class EscalationSettings {

    public record Escalation(EscalationPolicy policy, Map<UserId, User> people) {}

    private final Departments departments;
    private final EscalationPolicies policies;
    private final Users users;
    private final ApplicationEventPublisher events;
    private final DepartmentLeads leads;

    public EscalationSettings(
            Departments departments,
            EscalationPolicies policies,
            Users users,
            ApplicationEventPublisher events,
            DepartmentLeads leads) {
        this.leads = leads;
        this.departments = departments;
        this.policies = policies;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Escalation escalation(DepartmentId id) {
        EscalationPolicy policy = policies.find(department(id).id());
        return new Escalation(policy, peopleOf(policy));
    }

    @StaffOnly
    @Transactional
    public Escalation save(DepartmentId id, EscalationPolicy policy, User actor) {
        leads.check(actor, id);
        Department department = department(id);
        Map<UserId, User> people = peopleOf(policy);
        boolean everyoneIsStaff = policy.steps().stream()
                .map(EscalationStep::user)
                .filter(Objects::nonNull)
                .allMatch(user -> people.containsKey(user)
                        && Objects.requireNonNull(people.get(user)).role().isStaff());
        if (!everyoneIsStaff) {
            throw new InvalidInputException("only agents and admins can be escalated to");
        }
        EscalationPolicy before = policies.find(id);
        policies.save(id, policy);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("steps", describe(before, peopleOf(before)), describe(policy, people)));
        if (!changes.isEmpty()) {
            events.publishEvent(new DepartmentChanged(
                    actor, department.name(), DepartmentChanged.Kind.ESCALATION_CHANGED, changes));
        }
        return new Escalation(policy, people);
    }

    private Map<UserId, User> peopleOf(EscalationPolicy policy) {
        Map<UserId, User> people = new LinkedHashMap<>();
        policy.steps().stream()
                .map(EscalationStep::user)
                .filter(Objects::nonNull)
                .forEach(id -> users.findById(id).ifPresent(user -> people.put(id, user)));
        return people;
    }

    private static String describe(EscalationPolicy policy, Map<UserId, User> people) {
        return policy.steps().stream()
                .map(step -> step.afterMinutes() + " 分後: "
                        + switch (step.target()) {
                            case NEXT_ON_CALL -> "次の当番";
                            case ADMINS -> "管理者全員";
                            case USER ->
                                Objects.requireNonNull(people.get(step.user())).displayName();
                        })
                .collect(Collectors.joining("、"));
    }

    private Department department(DepartmentId id) {
        return departments.findById(id).orElseThrow(() -> new NotFoundException("no department " + id.value()));
    }
}
