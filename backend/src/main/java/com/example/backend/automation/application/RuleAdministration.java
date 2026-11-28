package com.example.backend.automation.application;

import com.example.backend.automation.domain.AutomationRule;
import com.example.backend.automation.domain.RuleAction;
import com.example.backend.automation.domain.RuleDraft;
import com.example.backend.automation.domain.RuleId;
import com.example.backend.automation.domain.RuleRun;
import com.example.backend.identity.application.StaffDirectory;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.application.Workflows;
import com.example.backend.request.domain.StatusId;
import com.example.backend.request.domain.WorkflowStatus;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class RuleAdministration {

    private final ProjectAdministration projects;
    private final Workflows workflows;
    private final StaffDirectory staff;
    private final AutomationRules rules;

    public RuleAdministration(
            ProjectAdministration projects, Workflows workflows, StaffDirectory staff, AutomationRules rules) {
        this.projects = projects;
        this.workflows = workflows;
        this.staff = staff;
        this.rules = rules;
    }

    @Transactional(readOnly = true)
    public List<AutomationRule> list(ProjectKey key) {
        return rules.findByProject(projectId(key));
    }

    @Transactional
    public AutomationRule create(ProjectKey key, RuleDraft draft) {
        check(key, draft);
        return rules.insert(projectId(key), draft);
    }

    @Transactional
    public AutomationRule update(ProjectKey key, RuleId id, RuleDraft draft) {
        check(key, draft);
        return rules.update(projectId(key), id, draft).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public void delete(ProjectKey key, RuleId id) {
        if (!rules.delete(projectId(key), id)) {
            throw notFound(id);
        }
    }

    @Transactional(readOnly = true)
    public List<RuleRun> runs(ProjectKey key, RuleId id) {
        AutomationRule rule = rules.find(projectId(key), id).orElseThrow(() -> notFound(id));
        return rules.recentRuns(rule.id());
    }

    private void check(ProjectKey key, RuleDraft draft) {
        Set<StatusId> named = new HashSet<>(draft.conditions().statuses());
        for (RuleAction action : draft.actions()) {
            switch (action) {
                case RuleAction.MoveTo(StatusId to) -> named.add(to);
                case RuleAction.Assign(UserId assignee)
                when assignee != null && staff.findStaff(assignee).isEmpty() ->
                    throw new InvalidInputException("only agents and admins can be assigned");
                default -> {}
            }
        }
        Set<StatusId> statuses =
                workflows.get(key).statuses().stream().map(WorkflowStatus::id).collect(Collectors.toSet());
        if (!statuses.containsAll(named)) {
            throw new InvalidInputException("a rule may name only statuses of the project's workflow");
        }
        Set<RequestTypeId> requestTypes =
                projects.listRequestTypes(key).stream().map(RequestType::id).collect(Collectors.toSet());
        if (!requestTypes.containsAll(draft.conditions().requestTypes())) {
            throw new InvalidInputException("a rule may name only request types of the project");
        }
    }

    private ProjectId projectId(ProjectKey key) {
        return projects.getProject(key).id();
    }

    private static NotFoundException notFound(RuleId id) {
        return new NotFoundException("no automation rule " + id.value());
    }
}
