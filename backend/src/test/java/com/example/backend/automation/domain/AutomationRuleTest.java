package com.example.backend.automation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.ApprovalDecision;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.StatusCategory;
import com.example.backend.request.domain.TestRequests;
import com.example.backend.request.domain.WorkflowStatus;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class AutomationRuleTest {

    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final WorkflowStatus IN_PROGRESS = TestRequests.status(StatusCategory.IN_PROGRESS);
    private static final RequestTypeId TYPE = new RequestTypeId(UUID.randomUUID());
    private static final Conditions ANY = new Conditions(Set.of(), Set.of(), Set.of());
    private static final List<RuleAction> COMMENT = List.of(new RuleAction.Comment("受付", false));

    @Test
    void peopleChangingStatusOrReportersReplyingInPublicSetOffRules() {
        assertThat(Trigger.of(activity(AGENT, statusChange()), REPORTER)).contains(Trigger.STATUS_CHANGED);
        assertThat(Trigger.of(activity(REPORTER, statusChange()), REPORTER)).contains(Trigger.STATUS_CHANGED);
        assertThat(Trigger.of(activity(REPORTER, new ActivityChange.Commented("返信", false)), REPORTER))
                .contains(Trigger.CUSTOMER_REPLIED);
    }

    @Test
    void otherChangesAndEverythingRulesDoSetOffNothing() {
        assertThat(Trigger.of(activity(AGENT, new ActivityChange.Commented("返信", false)), REPORTER))
                .isEmpty();
        assertThat(Trigger.of(activity(REPORTER, new ActivityChange.Commented("メモ", true)), REPORTER))
                .isEmpty();
        assertThat(Trigger.of(
                        activity(AGENT, new ActivityChange.PriorityChanged(Priority.LOW, Priority.HIGH)), REPORTER))
                .isEmpty();
        assertThat(Trigger.of(activity(AGENT, new ActivityChange.ApprovalDecided(ApprovalDecision.APPROVED)), REPORTER))
                .isEmpty();
        Activity byRule = new Activity(new Actor.Rule("自動"), statusChange(), Instant.EPOCH);
        assertThat(Trigger.of(byRule, REPORTER)).isEqualTo(Optional.empty());
    }

    @Test
    void emptyConditionsMatchEveryRequest() {
        assertThat(ANY.matches(request(null, Priority.LOWEST))).isTrue();
    }

    @Test
    void everyNamedConditionMustMatch() {
        Conditions conditions = new Conditions(Set.of(TYPE), Set.of(Priority.HIGH), Set.of(IN_PROGRESS.id()));

        assertThat(conditions.matches(request(TYPE, Priority.HIGH))).isTrue();
        assertThat(conditions.matches(request(new RequestTypeId(UUID.randomUUID()), Priority.HIGH)))
                .isFalse();
        assertThat(conditions.matches(request(null, Priority.HIGH))).isFalse();
        assertThat(conditions.matches(request(TYPE, Priority.LOW))).isFalse();
        assertThat(new Conditions(
                                Set.of(),
                                Set.of(),
                                Set.of(TestRequests.status(StatusCategory.RESOLVED)
                                        .id()))
                        .matches(request(TYPE, Priority.HIGH)))
                .isFalse();
    }

    @Test
    void enabledRulesFireOnTheirOwnTriggerWhenTheConditionsMatch() {
        ServiceRequest request = request(TYPE, Priority.HIGH);
        AutomationRule rule = rule(true, ANY);

        assertThat(rule.firesOn(Trigger.STATUS_CHANGED, request)).isTrue();
        assertThat(rule.firesOn(Trigger.REQUEST_CREATED, request)).isFalse();
        assertThat(rule(false, ANY).firesOn(Trigger.STATUS_CHANGED, request)).isFalse();
        assertThat(rule(true, new Conditions(Set.of(), Set.of(Priority.LOW), Set.of()))
                        .firesOn(Trigger.STATUS_CHANGED, request))
                .isFalse();
    }

    @Test
    void draftsNeedANameAndOneToFiveActions() {
        assertThat(new RuleDraft(" 受付 ", true, Trigger.REQUEST_CREATED, ANY, COMMENT).name())
                .isEqualTo("受付");
        assertThat(new RuleDraft("受付", true, Trigger.REQUEST_CREATED, ANY, Collections.nCopies(5, COMMENT.getFirst()))
                        .actions())
                .hasSize(5);
        assertThatThrownBy(() -> new RuleDraft(" ", true, Trigger.REQUEST_CREATED, ANY, COMMENT))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleDraft("受付", true, Trigger.REQUEST_CREATED, ANY, List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleDraft(
                        "受付", true, Trigger.REQUEST_CREATED, ANY, Collections.nCopies(6, COMMENT.getFirst())))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleAction.Comment(" ", false)).isInstanceOf(InvalidInputException.class);
    }

    private static AutomationRule rule(boolean enabled, Conditions conditions) {
        return new AutomationRule(
                new RuleId(UUID.randomUUID()), "受付", enabled, Trigger.STATUS_CHANGED, conditions, COMMENT);
    }

    private static Activity activity(Participant actor, ActivityChange change) {
        return new Activity(new Actor.Person(actor), change, Instant.EPOCH);
    }

    private static ActivityChange statusChange() {
        return new ActivityChange.StatusChanged(
                TestRequests.label(StatusCategory.WAITING_FOR_SUPPORT), TestRequests.label(StatusCategory.IN_PROGRESS));
    }

    private static ServiceRequest request(@Nullable RequestTypeId type, Priority priority) {
        ServiceRequest request = TestRequests.request(
                new RequestKey(new ProjectKey("IT"), 1), IN_PROGRESS, priority, REPORTER, null, Instant.EPOCH);
        return new ServiceRequest(
                request.id(),
                request.key(),
                type,
                request.requestTypeName(),
                request.content(),
                request.status(),
                request.nextStatuses(),
                request.priority(),
                request.reporter(),
                request.assignee(),
                request.sharedWith(),
                request.approval(),
                request.createdAt(),
                request.updatedAt());
    }
}
