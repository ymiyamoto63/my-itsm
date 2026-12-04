package com.example.backend.servicedesk.bulk.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.Priority;
import org.jspecify.annotations.Nullable;

public sealed interface BulkChange {

    record Assign(@Nullable UserId assignee) implements BulkChange {}

    record Prioritize(Priority priority) implements BulkChange {}

    record Move(String statusName) implements BulkChange {}

    record AddLabel(Label label) implements BulkChange {}
}
