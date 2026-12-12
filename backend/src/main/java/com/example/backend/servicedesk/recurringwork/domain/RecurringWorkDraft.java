package com.example.backend.servicedesk.recurringwork.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Priority;

public record RecurringWorkDraft(
        RequestTypeId requestType,
        String summary,
        String details,
        UserId reporter,
        Priority priority,
        Recurrence recurrence,
        boolean enabled) {

    public RecurringWork as(RecurringWorkId id) {
        return new RecurringWork(id, requestType, summary, details, reporter, priority, recurrence, enabled);
    }
}
