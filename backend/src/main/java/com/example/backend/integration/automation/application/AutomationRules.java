package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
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

    void delete(ProjectId project, RuleId id);

    void recordRun(RuleId rule, RequestId request, RuleRun.Outcome outcome, String detail);

    List<RuleRun> recentRuns(RuleId rule);
}
