package com.example.backend.integration.automation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import com.example.backend.servicedesk.request.domain.TestRequests;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
import com.example.backend.shared.domain.InvalidInputException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class AutomationRuleTest {

    private static final Participant REPORTER = new Participant(new UserId(UUID.randomUUID()), "アリス");
    private static final Participant AGENT = new Participant(new UserId(UUID.randomUUID()), "担当者");
    private static final WorkflowStatus IN_PROGRESS = TestRequests.status(StatusCategory.IN_PROGRESS);
    private static final RequestTypeId TYPE = new RequestTypeId(UUID.randomUUID());
    private static final Conditions ANY = conditions(Set.of(), Set.of(), Set.of());
    private static final List<RuleAction> COMMENT = List.of(new RuleAction.Comment("受付", false));

    @Test
    void peopleChangingRequestsOrCommentingSetOffRules() {
        assertThat(Trigger.of(activity(AGENT, statusChange()), REPORTER)).containsExactly(Trigger.STATUS_CHANGED);
        assertThat(Trigger.of(activity(REPORTER, statusChange()), REPORTER)).containsExactly(Trigger.STATUS_CHANGED);
        assertThat(Trigger.of(
                        activity(AGENT, new ActivityChange.PriorityChanged(Priority.LOW, Priority.HIGH)), REPORTER))
                .containsExactly(Trigger.PRIORITY_CHANGED);
        assertThat(Trigger.of(activity(AGENT, new ActivityChange.AssigneeChanged(null, AGENT)), REPORTER))
                .containsExactly(Trigger.ASSIGNEE_CHANGED);
    }

    @Test
    void aPublicReplyFromTheReporterIsAlsoACustomerReply() {
        assertThat(Trigger.of(activity(REPORTER, new ActivityChange.Commented("返信", false)), REPORTER))
                .containsExactly(Trigger.CUSTOMER_REPLIED, Trigger.COMMENT_ADDED);
        assertThat(Trigger.of(activity(AGENT, new ActivityChange.Commented("返信", false)), REPORTER))
                .containsExactly(Trigger.COMMENT_ADDED);
        assertThat(Trigger.of(activity(REPORTER, new ActivityChange.Commented("メモ", true)), REPORTER))
                .containsExactly(Trigger.COMMENT_ADDED);
    }

    @Test
    void otherChangesAndEverythingRulesDoSetOffNothing() {
        assertThat(Trigger.of(activity(AGENT, new ActivityChange.ApprovalDecided(ApprovalDecision.APPROVED)), REPORTER))
                .isEmpty();
        Activity byRule =
                new Activity(new ActivityId(UUID.randomUUID()), new Actor.Rule("自動"), statusChange(), Instant.EPOCH);
        assertThat(Trigger.of(byRule, REPORTER)).isEmpty();
    }

    @Test
    void emptyConditionsMatchEveryRequest() {
        assertThat(ANY.matches(request(null, Priority.LOWEST))).isTrue();
    }

    @Test
    void everyNamedConditionMustMatch() {
        Conditions conditions = conditions(Set.of(TYPE), Set.of(Priority.HIGH), Set.of(IN_PROGRESS.id()));

        assertThat(conditions.matches(request(TYPE, Priority.HIGH))).isTrue();
        assertThat(conditions.matches(request(new RequestTypeId(UUID.randomUUID()), Priority.HIGH)))
                .isFalse();
        assertThat(conditions.matches(request(null, Priority.HIGH))).isFalse();
        assertThat(conditions.matches(request(TYPE, Priority.LOW))).isFalse();
        assertThat(conditions(
                                Set.of(),
                                Set.of(),
                                Set.of(TestRequests.status(StatusCategory.RESOLVED)
                                        .id()))
                        .matches(request(TYPE, Priority.HIGH)))
                .isFalse();
    }

    @Test
    void workCategoriesLabelsAndTheAssigneeNarrowTheRequests() {
        ServiceRequest unassigned = request(TYPE, Priority.HIGH);
        ServiceRequest assigned = withAssignee(unassigned);
        WorkCategory category = unassigned.workCategory();
        WorkCategory other = Arrays.stream(WorkCategory.values())
                .filter(value -> value != category)
                .findFirst()
                .orElseThrow();

        assertThat(only(Set.of(category), Labels.of(Set.of()), AssigneePresence.ANY)
                        .matches(unassigned))
                .isTrue();
        assertThat(only(Set.of(other), Labels.of(Set.of()), AssigneePresence.ANY)
                        .matches(unassigned))
                .isFalse();
        assertThat(only(Set.of(), Labels.of(Set.of("VPN", "至急")), AssigneePresence.ANY)
                        .matches(labelled(unassigned, "至急")))
                .isTrue();
        assertThat(only(Set.of(), Labels.of(Set.of("VPN")), AssigneePresence.ANY)
                        .matches(labelled(unassigned, "至急")))
                .isFalse();
        assertThat(only(Set.of(), Labels.of(Set.of("VPN")), AssigneePresence.ANY)
                        .matches(unassigned))
                .isFalse();
        assertThat(only(Set.of(), Labels.of(Set.of()), AssigneePresence.UNASSIGNED)
                        .matches(unassigned))
                .isTrue();
        assertThat(only(Set.of(), Labels.of(Set.of()), AssigneePresence.UNASSIGNED)
                        .matches(assigned))
                .isFalse();
        assertThat(only(Set.of(), Labels.of(Set.of()), AssigneePresence.ASSIGNED)
                        .matches(assigned))
                .isTrue();
        assertThat(only(Set.of(), Labels.of(Set.of()), AssigneePresence.ASSIGNED)
                        .matches(unassigned))
                .isFalse();
        assertThat(only(Set.of(), Labels.of(Set.of()), AssigneePresence.ANY).matches(assigned))
                .isTrue();
    }

    @Test
    void enabledRulesFireOnTheirOwnTriggerWhenTheConditionsMatch() {
        ServiceRequest request = request(TYPE, Priority.HIGH);
        AutomationRule rule = rule(true, ANY);

        assertThat(rule.firesOn(Trigger.STATUS_CHANGED, request)).isTrue();
        assertThat(rule.firesOn(Trigger.REQUEST_CREATED, request)).isFalse();
        assertThat(rule(false, ANY).firesOn(Trigger.STATUS_CHANGED, request)).isFalse();
        assertThat(rule(true, conditions(Set.of(), Set.of(Priority.LOW), Set.of()))
                        .firesOn(Trigger.STATUS_CHANGED, request))
                .isFalse();
    }

    @Test
    void draftsNeedANameAndOneToFiveActions() {
        assertThat(new RuleDraft(" 受付 ", true, Trigger.REQUEST_CREATED, null, ANY, COMMENT).name())
                .isEqualTo("受付");
        assertThat(new RuleDraft(
                                "受付",
                                true,
                                Trigger.REQUEST_CREATED,
                                null,
                                ANY,
                                Collections.nCopies(5, COMMENT.getFirst()))
                        .actions())
                .hasSize(5);
        assertThatThrownBy(() -> new RuleDraft(" ", true, Trigger.REQUEST_CREATED, null, ANY, COMMENT))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleDraft("受付", true, Trigger.REQUEST_CREATED, null, ANY, List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleDraft(
                        "受付", true, Trigger.REQUEST_CREATED, null, ANY, Collections.nCopies(6, COMMENT.getFirst())))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleAction.Comment(" ", false)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void onlyTimedTriggersWaitAndTheyWaitAMinuteToThirtyDays() {
        assertThat(new RuleDraft("放置", true, Trigger.REQUEST_IDLE, Duration.ofMinutes(1), ANY, COMMENT).delay())
                .isEqualTo(Duration.ofMinutes(1));
        assertThat(new RuleDraft("放置", true, Trigger.SLA_NEARLY_BREACHED, Duration.ofDays(30), ANY, COMMENT).delay())
                .isEqualTo(Duration.ofDays(30));
        assertThatThrownBy(() -> new RuleDraft("放置", true, Trigger.REQUEST_IDLE, null, ANY, COMMENT))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleDraft("放置", true, Trigger.STATUS_CHANGED, Duration.ofHours(1), ANY, COMMENT))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleDraft("放置", true, Trigger.REQUEST_IDLE, Duration.ofSeconds(59), ANY, COMMENT))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleDraft(
                        "放置", true, Trigger.REQUEST_IDLE, Duration.ofDays(30).plusMinutes(1), ANY, COMMENT))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void slaRulesAreDueWhenARunningClockHasNoMoreThanTheirDelayLeft() {
        AutomationRule rule = new AutomationRule(
                new RuleId(UUID.randomUUID()),
                "期限",
                true,
                Trigger.SLA_NEARLY_BREACHED,
                Duration.ofHours(1),
                ANY,
                COMMENT);

        assertThat(rule.isDueFor(List.of(clock(SlaClock.Phase.RUNNING, 180)), List.of()))
                .isTrue();
        assertThat(rule.isDueFor(List.of(clock(SlaClock.Phase.RUNNING, 179)), List.of()))
                .isFalse();
        assertThat(rule.isDueFor(List.of(clock(SlaClock.Phase.RUNNING, 300)), List.of()))
                .isTrue();
        assertThat(rule.isDueFor(
                        List.of(clock(SlaClock.Phase.RUNNING, 0), clock(SlaClock.Phase.RUNNING, 200)), List.of()))
                .isTrue();
        assertThat(rule.isDueFor(List.of(clock(SlaClock.Phase.PAUSED, 200)), List.of()))
                .isFalse();
        assertThat(rule.isDueFor(List.of(clock(SlaClock.Phase.STOPPED, 200)), List.of()))
                .isFalse();
        assertThat(rule(true, ANY).isDueFor(List.of(clock(SlaClock.Phase.RUNNING, 300)), List.of()))
                .isFalse();
    }

    @Test
    void slaRulesAlsoWatchTheMetricsOfTheSupportDesk() {
        AutomationRule rule = new AutomationRule(
                new RuleId(UUID.randomUUID()),
                "期限",
                true,
                Trigger.SLA_NEARLY_BREACHED,
                Duration.ofHours(1),
                ANY,
                COMMENT);
        List<SlaClock> farFromTheGoal = List.of(clock(SlaClock.Phase.RUNNING, 0));

        assertThat(rule.isDueFor(farFromTheGoal, List.of(custom(SlaClock.Phase.RUNNING, 60))))
                .isTrue();
        assertThat(rule.isDueFor(farFromTheGoal, List.of(custom(SlaClock.Phase.RUNNING, 59))))
                .isFalse();
        assertThat(rule.isDueFor(farFromTheGoal, List.of(custom(SlaClock.Phase.PAUSED, 100))))
                .isFalse();
        assertThat(rule.isDueFor(farFromTheGoal, List.of(custom(SlaClock.Phase.STOPPED, 100))))
                .isFalse();
        assertThat(rule.isDueFor(List.of(), List.of(custom(SlaClock.Phase.RUNNING, 100))))
                .isTrue();
        assertThat(rule(true, ANY).isDueFor(List.of(), List.of(custom(SlaClock.Phase.RUNNING, 100))))
                .isFalse();
    }

    @Test
    void mailsNameAnAddressOnlyWhenTheyGoToOne() {
        EmailAddress team = new EmailAddress("team@example.com");
        assertThat(new RuleAction.Notify(RuleAction.Recipient.ADDRESS, team, " 件名 ", " 本文 "))
                .isEqualTo(new RuleAction.Notify(RuleAction.Recipient.ADDRESS, team, "件名", "本文"));
        assertThat(new RuleAction.Notify(RuleAction.Recipient.REPORTER, null, "件名", "本文").address())
                .isNull();
        assertThatThrownBy(() -> new RuleAction.Notify(RuleAction.Recipient.ADDRESS, null, "件名", "本文"))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleAction.Notify(RuleAction.Recipient.ASSIGNEE, team, "件名", "本文"))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleAction.Notify(RuleAction.Recipient.ASSIGNEE, null, " ", "本文"))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new RuleAction.Notify(RuleAction.Recipient.ASSIGNEE, null, "件名", " "))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void webhooksCallAbsoluteHttpUrlsOfAtMostTwoThousandCharacters() {
        assertThat(new RuleAction.CallWebhook(URI.create("https://hooks.example.com/a")).url())
                .hasToString("https://hooks.example.com/a");
        assertThat(new RuleAction.CallWebhook(URI.create("http://localhost:8080/a"))
                        .url()
                        .getPort())
                .isEqualTo(8080);
        String longest = "https://hooks.example.com/" + "a".repeat(2000 - 26);
        assertThat(new RuleAction.CallWebhook(URI.create(longest)).url().toString())
                .hasSize(2000);
        for (String url : List.of("ftp://example.com/a", "/a", "mailto:a@example.com", "https:///a", longest + "a")) {
            assertThatThrownBy(() -> new RuleAction.CallWebhook(URI.create(url)))
                    .as(url)
                    .isInstanceOf(InvalidInputException.class);
        }
    }

    @Test
    void webhookEventsDescribeTheRequest() {
        ServiceRequest request = TestRequests.request(
                new RequestKey(new SupportDeskKey("IT"), 7),
                IN_PROGRESS,
                Priority.HIGH,
                REPORTER,
                AGENT,
                Instant.EPOCH);
        WebhookEvent event = WebhookEvent.of(
                rule(true, ANY),
                Trigger.STATUS_CHANGED,
                request,
                URI.create("https://desk.example.com/"),
                Instant.EPOCH);

        assertThat(event.request()).isEqualTo("IT-7");
        assertThat(event.rule()).isEqualTo("受付");
        assertThat(event.status()).isEqualTo(IN_PROGRESS.name());
        assertThat(event.statusCategory()).isEqualTo(StatusCategory.IN_PROGRESS);
        assertThat(event.reporter()).isEqualTo("アリス");
        assertThat(event.assignee()).isEqualTo("担当者");
        assertThat(event.link()).hasToString("https://desk.example.com/queue/IT-7");
        assertThat(WebhookEvent.of(
                                rule(true, ANY),
                                Trigger.STATUS_CHANGED,
                                request(null, Priority.LOW),
                                URI.create("https://desk.example.com/"),
                                Instant.EPOCH)
                        .assignee())
                .isNull();
    }

    private static SlaClock clock(SlaClock.Phase phase, long elapsedMinutes) {
        return new SlaClock(SlaMetric.RESOLUTION, phase, Duration.ofHours(4), Duration.ofMinutes(elapsedMinutes));
    }

    private static CustomSlaClock custom(SlaClock.Phase phase, long elapsedMinutes) {
        return new CustomSlaClock("着手まで", phase, Duration.ofHours(2), Duration.ofMinutes(elapsedMinutes));
    }

    private static AutomationRule rule(boolean enabled, Conditions conditions) {
        return new AutomationRule(
                new RuleId(UUID.randomUUID()), "受付", enabled, Trigger.STATUS_CHANGED, null, conditions, COMMENT);
    }

    private static Activity activity(Participant actor, ActivityChange change) {
        return new Activity(
                new ActivityId(UUID.randomUUID()), new Actor.Person(actor, actor.equals(AGENT)), change, Instant.EPOCH);
    }

    private static ActivityChange statusChange() {
        return new ActivityChange.StatusChanged(
                TestRequests.label(StatusCategory.WAITING_FOR_SUPPORT), TestRequests.label(StatusCategory.IN_PROGRESS));
    }

    private static Conditions conditions(Set<RequestTypeId> types, Set<Priority> priorities, Set<StatusId> statuses) {
        return new Conditions(types, priorities, statuses, Set.of(), Labels.of(Set.of()), AssigneePresence.ANY);
    }

    private static Conditions only(Set<WorkCategory> categories, Labels labels, AssigneePresence assignee) {
        return new Conditions(Set.of(), Set.of(), Set.of(), categories, labels, assignee);
    }

    private static ServiceRequest request(@Nullable RequestTypeId type, Priority priority) {
        ServiceRequest request = TestRequests.request(
                new RequestKey(new SupportDeskKey("IT"), 1), IN_PROGRESS, priority, REPORTER, null, Instant.EPOCH);
        return copy(request, type, null, Labels.of(List.of()));
    }

    private static ServiceRequest withAssignee(ServiceRequest request) {
        return copy(request, request.requestTypeId(), AGENT, request.labels());
    }

    private static ServiceRequest labelled(ServiceRequest request, String label) {
        return copy(request, request.requestTypeId(), request.assignee(), Labels.of(List.of(label)));
    }

    private static ServiceRequest copy(
            ServiceRequest request, @Nullable RequestTypeId type, @Nullable Participant assignee, Labels labels) {
        return new ServiceRequest(
                request.id(),
                request.key(),
                type,
                request.requestTypeName(),
                request.workCategory(),
                request.content(),
                request.status(),
                request.nextStatuses(),
                request.priority(),
                request.reporter(),
                request.reporterOrganizations(),
                assignee,
                request.team(),
                request.sharedWith(),
                request.participants(),
                request.approval(),
                request.problem(),
                request.changePlan(),
                labels,
                request.createdAt(),
                request.updatedAt());
    }
}
