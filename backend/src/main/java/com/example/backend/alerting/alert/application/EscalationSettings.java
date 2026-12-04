package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.application.AdminOnly;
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

    private final ServiceProjects projects;
    private final EscalationPolicies policies;
    private final Users users;
    private final ApplicationEventPublisher events;

    public EscalationSettings(
            ServiceProjects projects, EscalationPolicies policies, Users users, ApplicationEventPublisher events) {
        this.projects = projects;
        this.policies = policies;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Escalation escalation(ProjectKey key) {
        EscalationPolicy policy = policies.find(project(key).id());
        return new Escalation(policy, peopleOf(policy));
    }

    @AdminOnly
    @Transactional
    public Escalation save(ProjectKey key, EscalationPolicy policy, User actor) {
        ServiceProject project = project(key);
        Map<UserId, User> people = peopleOf(policy);
        boolean everyoneIsStaff = policy.steps().stream()
                .map(EscalationStep::user)
                .filter(Objects::nonNull)
                .allMatch(id -> people.containsKey(id)
                        && Objects.requireNonNull(people.get(id)).role().isStaff());
        if (!everyoneIsStaff) {
            throw new InvalidInputException("only agents and admins can be escalated to");
        }
        EscalationPolicy before = policies.find(project.id());
        policies.save(project.id(), policy);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("steps", describe(before, peopleOf(before)), describe(policy, people)));
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectSettingChanged(actor, key, ProjectSetting.ESCALATION, null, changes));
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

    private ServiceProject project(ProjectKey key) {
        return projects.findByKey(key).orElseThrow(() -> new NotFoundException("no project " + key.value()));
    }
}
