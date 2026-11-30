package com.example.backend.bulk.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Label;
import com.example.backend.request.domain.Priority;
import org.jspecify.annotations.Nullable;

public sealed interface BulkChange {

    record Assign(@Nullable UserId assignee) implements BulkChange {}

    record Prioritize(Priority priority) implements BulkChange {}

    record Move(String statusName) implements BulkChange {}

    record AddLabel(Label label) implements BulkChange {}
}
