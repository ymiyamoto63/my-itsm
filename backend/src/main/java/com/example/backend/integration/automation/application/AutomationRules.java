package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.Optional;

public interface AutomationRules {

    List<AutomationRule> findBySupportDesk(SupportDeskId supportDesk);

    List<AutomationRule> findEnabled(SupportDeskKey supportDesk, Trigger trigger);

    List<AutomationRule> findEnabledTimed();

    List<RequestKey> idleRequests(AutomationRule rule);

    List<RequestKey> unhandledOpenRequests(AutomationRule rule);

    Optional<AutomationRule> find(SupportDeskId supportDesk, RuleId id);

    AutomationRule insert(SupportDeskId supportDesk, RuleDraft draft);

    Optional<AutomationRule> update(SupportDeskId supportDesk, RuleId id, RuleDraft draft);

    void delete(SupportDeskId supportDesk, RuleId id);

    void recordRun(RuleId rule, RequestId request, RuleRun.Outcome outcome, String detail);

    List<RuleRun> recentRuns(RuleId rule);
}
