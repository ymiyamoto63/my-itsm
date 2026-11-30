package com.example.backend.request.web;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.domain.AssigneeFilter;
import com.example.backend.request.domain.DayCount;
import com.example.backend.request.domain.Label;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.QueueFilter;
import com.example.backend.request.domain.QueueOrder;
import com.example.backend.request.domain.SlaCondition;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SearchTerms;
import com.example.backend.team.domain.TeamId;
import com.example.backend.workflow.domain.StatusCategory;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

record QueueQuery(
        @Nullable List<String> project,
        @Nullable List<UUID> requestType,
        @Nullable List<WorkCategory> workCategory,
        @Nullable List<StatusCategory> status,
        @Nullable List<Priority> priority,
        @Nullable List<String> assignee,
        @Nullable List<UUID> team,
        @Nullable SlaCondition sla,
        @Nullable List<String> label,
        @Nullable String text,
        @Nullable String reporter,
        @Nullable Integer createdWithinDays,
        @Nullable Integer notUpdatedForDays,
        @Nullable QueueOrder order) {

    static final String ME = "me";
    static final String NOBODY = "none";

    QueueFilter toFilter() {
        List<String> assignees = Objects.requireNonNullElse(assignee, List.of());
        Set<UserId> users = assignees.stream()
                .filter(token -> !token.equals(ME) && !token.equals(NOBODY))
                .map(QueueQuery::userId)
                .collect(Collectors.toSet());
        return new QueueFilter(
                Objects.requireNonNullElse(project, List.<String>of()).stream()
                        .map(ProjectKey::new)
                        .collect(Collectors.toSet()),
                Objects.requireNonNullElse(requestType, List.<UUID>of()).stream()
                        .map(RequestTypeId::new)
                        .collect(Collectors.toSet()),
                Set.copyOf(Objects.requireNonNullElse(workCategory, List.of())),
                Set.copyOf(Objects.requireNonNullElse(status, List.of())),
                Set.copyOf(Objects.requireNonNullElse(priority, List.of())),
                new AssigneeFilter(assignees.contains(ME), assignees.contains(NOBODY), users),
                Objects.requireNonNullElse(team, List.<UUID>of()).stream()
                        .map(TeamId::new)
                        .collect(Collectors.toSet()),
                Objects.requireNonNullElse(sla, SlaCondition.ANY),
                Objects.requireNonNullElse(label, List.<String>of()).stream()
                        .map(Label::new)
                        .collect(Collectors.toSet()),
                new SearchTerms(Objects.requireNonNullElse(text, "")),
                new SearchTerms(Objects.requireNonNullElse(reporter, "")),
                createdWithinDays == null ? null : new DayCount(createdWithinDays),
                notUpdatedForDays == null ? null : new DayCount(notUpdatedForDays),
                Objects.requireNonNullElse(order, QueueOrder.RECENTLY_UPDATED));
    }

    private static UserId userId(String token) {
        try {
            return new UserId(UUID.fromString(token));
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException("assignee must be me, none or a user id");
        }
    }
}
