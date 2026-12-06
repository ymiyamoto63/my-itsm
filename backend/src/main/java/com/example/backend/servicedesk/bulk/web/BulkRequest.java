package com.example.backend.servicedesk.bulk.web;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.bulk.domain.BulkChange;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record BulkRequest(
        @NotNull List<@NotNull String> keys, @NotNull @Valid Change change) {

    List<RequestKey> requestKeys() {
        return keys.stream().map(RequestKey::parse).toList();
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
        @JsonSubTypes.Type(value = Assign.class, name = "ASSIGN"),
        @JsonSubTypes.Type(value = Prioritize.class, name = "PRIORITY"),
        @JsonSubTypes.Type(value = Move.class, name = "STATUS"),
        @JsonSubTypes.Type(value = AddLabel.class, name = "LABEL")
    })
    sealed interface Change {
        BulkChange toChange();
    }

    record Assign(@Nullable UUID assigneeId) implements Change {
        @Override
        public BulkChange toChange() {
            return new BulkChange.Assign(assigneeId == null ? null : new UserId(assigneeId));
        }
    }

    record Prioritize(@NotNull Priority priority) implements Change {
        @Override
        public BulkChange toChange() {
            return new BulkChange.Prioritize(priority);
        }
    }

    record AddLabel(@NotNull String label) implements Change {
        @Override
        public BulkChange toChange() {
            return new BulkChange.AddLabel(new Label(label));
        }
    }

    record Move(@NotNull String status) implements Change {
        @Override
        public BulkChange toChange() {
            return new BulkChange.Move(status);
        }
    }
}
