package com.example.backend.automation.application;

import com.example.backend.automation.domain.AutomationRule;
import com.example.backend.automation.domain.RuleDraft;
import com.example.backend.automation.domain.RuleId;
import com.example.backend.automation.domain.RuleRun;
import com.example.backend.automation.domain.Trigger;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import java.util.List;
import java.util.Optional;

public interface AutomationRules {

    List<AutomationRule> findByProject(ProjectId project);

    List<AutomationRule> findEnabled(ProjectKey project, Trigger trigger);

    List<AutomationRule> findEnabledTimed();

    List<RequestKey> idleRequests(AutomationRule rule);

    List<RequestKey> unhandledOpenRequests(AutomationRule rule);

    Optional<AutomationRule> find(ProjectId project, RuleId id);

    AutomationRule insert(ProjectId project, RuleDraft draft);

    Optional<AutomationRule> update(ProjectId project, RuleId id, RuleDraft draft);

    boolean delete(ProjectId project, RuleId id);

    void recordRun(RuleId rule, RequestId request, RuleRun.Outcome outcome, String detail);

    List<RuleRun> recentRuns(RuleId rule);
}
