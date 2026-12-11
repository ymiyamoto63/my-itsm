package com.example.backend.integration.automation.application;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.Optional;

public interface AutomationRules {

    List<AutomationRule> findByItService(ItServiceId itService);

    List<AutomationRule> findEnabled(ItServiceKey itService, Trigger trigger);

    List<AutomationRule> findEnabledTimed();

    List<WaitingRequest> waitingRequests(AutomationRule rule);

    List<RequestKey> unhandledOpenRequests(AutomationRule rule);

    Optional<AutomationRule> find(ItServiceId itService, RuleId id);

    AutomationRule insert(ItServiceId itService, RuleDraft draft);

    Optional<AutomationRule> update(ItServiceId itService, RuleId id, RuleDraft draft);

    void delete(ItServiceId itService, RuleId id);

    void recordRun(RuleId rule, RequestId request, RuleRun.Outcome outcome, String detail);

    List<RuleRun> recentRuns(RuleId rule);
}
