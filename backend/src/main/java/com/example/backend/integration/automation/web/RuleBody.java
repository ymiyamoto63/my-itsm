package com.example.backend.integration.automation.web;

import com.example.backend.integration.automation.domain.AssigneePresence;
import com.example.backend.integration.automation.domain.AutomationRule;
import com.example.backend.integration.automation.domain.ChatService;
import com.example.backend.integration.automation.domain.Conditions;
import com.example.backend.integration.automation.domain.Delay;
import com.example.backend.integration.automation.domain.RuleAction;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

record RuleBody(
        @NotNull String name,
        @NotNull Boolean enabled,
        @NotNull Trigger trigger,
        @Nullable Integer delayAmount,
        Delay.@Nullable Unit delayUnit,
        @NotNull @Valid ConditionsBody conditions,
        @NotNull List<@NotNull @Valid ActionBody> actions) {

    record ConditionsBody(
            @NotNull List<@NotNull UUID> requestTypes,
            @NotNull List<@NotNull Priority> priorities,
            @NotNull List<@NotNull UUID> statuses,
            @NotNull List<@NotNull WorkCategory> workCategories,
            @NotNull List<@NotNull String> labels,
            @NotNull AssigneePresence assignee) {}

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
        @JsonSubTypes.Type(value = Assign.class, name = "ASSIGN"),
        @JsonSubTypes.Type(value = SetPriority.class, name = "SET_PRIORITY"),
        @JsonSubTypes.Type(value = MoveTo.class, name = "MOVE_TO"),
        @JsonSubTypes.Type(value = AddLabel.class, name = "ADD_LABEL"),
        @JsonSubTypes.Type(value = RemoveLabel.class, name = "REMOVE_LABEL"),
        @JsonSubTypes.Type(value = HandOver.class, name = "HAND_OVER"),
        @JsonSubTypes.Type(value = Comment.class, name = "COMMENT"),
        @JsonSubTypes.Type(value = Notify.class, name = "NOTIFY"),
        @JsonSubTypes.Type(value = Webhook.class, name = "WEBHOOK"),
        @JsonSubTypes.Type(value = Chat.class, name = "CHAT")
    })
    sealed interface ActionBody {}

    record Assign(@Nullable UUID assignee) implements ActionBody {}

    record SetPriority(@NotNull Priority priority) implements ActionBody {}

    record MoveTo(@NotNull UUID status) implements ActionBody {}

    record AddLabel(@NotNull String label) implements ActionBody {}

    record RemoveLabel(@NotNull String label) implements ActionBody {}

    record HandOver(@NotNull UUID team) implements ActionBody {}

    record Comment(@NotNull String body, @NotNull Boolean internal) implements ActionBody {}

    record Notify(
            @NotNull RuleAction.Recipient recipient,
            @Nullable String address,
            @NotNull String subject,
            @NotNull String body)
            implements ActionBody {}

    record Webhook(@NotNull String url) implements ActionBody {}

    record Chat(
            @NotNull ChatService service,
            @NotNull String url,
            @NotNull String message) implements ActionBody {}

    private static @Nullable Delay delayOf(@Nullable Integer delayAmount, Delay.@Nullable Unit delayUnit) {
        if (delayAmount == null && delayUnit == null) {
            return null;
        }
        if (delayAmount == null || delayUnit == null) {
            throw new InvalidInputException("a delay needs both an amount and a unit");
        }
        return Delay.of(delayUnit, delayAmount);
    }

    static RuleBody of(AutomationRule rule) {
        Conditions conditions = rule.conditions();
        Delay delay = rule.delay();
        return new RuleBody(
                rule.name(),
                rule.enabled(),
                rule.trigger(),
                delay == null ? null : delay.amount(),
                delay == null ? null : delay.unit(),
                new ConditionsBody(
                        conditions.requestTypes().stream()
                                .map(RequestTypeId::value)
                                .sorted()
                                .toList(),
                        conditions.priorities().stream().sorted().toList(),
                        conditions.statuses().stream()
                                .map(StatusId::value)
                                .sorted()
                                .toList(),
                        conditions.workCategories().stream().sorted().toList(),
                        conditions.labels().names(),
                        conditions.assignee()),
                rule.actions().stream().map(RuleBody::body).toList());
    }

    RuleDraft toDraft() {
        return new RuleDraft(
                name,
                enabled,
                trigger,
                delayOf(delayAmount, delayUnit),
                new Conditions(
                        conditions.requestTypes().stream()
                                .map(RequestTypeId::new)
                                .collect(Collectors.toSet()),
                        Set.copyOf(conditions.priorities()),
                        conditions.statuses().stream().map(StatusId::new).collect(Collectors.toSet()),
                        Set.copyOf(conditions.workCategories()),
                        Labels.of(conditions.labels()),
                        conditions.assignee()),
                actions.stream().map(RuleBody::action).toList());
    }

    private static ActionBody body(RuleAction action) {
        return switch (action) {
            case RuleAction.Assign(var assignee) -> new Assign(assignee == null ? null : assignee.value());
            case RuleAction.SetPriority(var priority) -> new SetPriority(priority);
            case RuleAction.MoveTo(var status) -> new MoveTo(status.value());
            case RuleAction.AddLabel(var label) -> new AddLabel(label.value());
            case RuleAction.RemoveLabel(var label) -> new RemoveLabel(label.value());
            case RuleAction.HandOver(var team) -> new HandOver(team.value());
            case RuleAction.Comment(var body, var internal) -> new Comment(body, internal);
            case RuleAction.Notify(var recipient, var address, var subject, var body) ->
                new Notify(recipient, address == null ? null : address.value(), subject, body);
            case RuleAction.CallWebhook(var url) -> new Webhook(url.toString());
            case RuleAction.PostToChat(var service, var url, var message) -> new Chat(service, url.toString(), message);
        };
    }

    private static RuleAction action(ActionBody body) {
        return switch (body) {
            case Assign(var assignee) -> new RuleAction.Assign(assignee == null ? null : new UserId(assignee));
            case SetPriority(var priority) -> new RuleAction.SetPriority(priority);
            case MoveTo(var status) -> new RuleAction.MoveTo(new StatusId(status));
            case AddLabel(var label) -> new RuleAction.AddLabel(new Label(label));
            case RemoveLabel(var label) -> new RuleAction.RemoveLabel(new Label(label));
            case HandOver(var team) -> new RuleAction.HandOver(new TeamId(team));
            case Comment(var text, var internal) -> new RuleAction.Comment(text, internal);
            case Notify(var recipient, var address, var subject, var text) ->
                new RuleAction.Notify(recipient, address == null ? null : emailOf(address), subject, text);
            case Webhook(var url) -> new RuleAction.CallWebhook(uriOf(url));
            case Chat(var service, var url, var message) -> new RuleAction.PostToChat(service, uriOf(url), message);
        };
    }

    private static EmailAddress emailOf(String address) {
        return EmailAddress.parse(address)
                .orElseThrow(() -> new InvalidInputException("not an email address: " + address));
    }

    private static URI uriOf(String url) {
        try {
            return new URI(url.strip());
        } catch (URISyntaxException invalid) {
            throw new InvalidInputException("not a URL: " + url);
        }
    }
}
