package com.example.backend.request.web;

import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestStatus;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

record ActivityResponse(ParticipantResponse actor, Instant at, Change change) {

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
        @JsonSubTypes.Type(value = StatusChanged.class, name = "STATUS_CHANGED"),
        @JsonSubTypes.Type(value = AssigneeChanged.class, name = "ASSIGNEE_CHANGED"),
        @JsonSubTypes.Type(value = PriorityChanged.class, name = "PRIORITY_CHANGED"),
        @JsonSubTypes.Type(value = Commented.class, name = "COMMENTED")
    })
    sealed interface Change {}

    record StatusChanged(RequestStatus from, RequestStatus to) implements Change {}

    record AssigneeChanged(
            @Nullable ParticipantResponse from, @Nullable ParticipantResponse to) implements Change {}

    record PriorityChanged(Priority from, Priority to) implements Change {}

    record Commented(String body, boolean internal) implements Change {}

    static ActivityResponse of(Activity activity) {
        return new ActivityResponse(
                ParticipantResponse.of(activity.actor()), activity.at(), changeOf(activity.change()));
    }

    private static Change changeOf(ActivityChange change) {
        return switch (change) {
            case ActivityChange.StatusChanged(RequestStatus from, RequestStatus to) -> new StatusChanged(from, to);
            case ActivityChange.AssigneeChanged assigneeChanged ->
                new AssigneeChanged(
                        ParticipantResponse.ofNullable(assigneeChanged.from()),
                        ParticipantResponse.ofNullable(assigneeChanged.to()));
            case ActivityChange.PriorityChanged(Priority from, Priority to) -> new PriorityChanged(from, to);
            case ActivityChange.Commented(String body, boolean internal) -> new Commented(body, internal);
        };
    }
}
