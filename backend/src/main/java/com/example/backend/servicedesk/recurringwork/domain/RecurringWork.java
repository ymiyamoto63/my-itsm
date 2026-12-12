package com.example.backend.servicedesk.recurringwork.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.FieldValue;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalDate;

public record RecurringWork(
        RecurringWorkId id,
        RequestTypeId requestType,
        String summary,
        String details,
        UserId reporter,
        Priority priority,
        Recurrence recurrence,
        boolean enabled) {

    public static final String MONTH_PLACEHOLDER = "{年月}";
    public static final String DATE_PLACEHOLDER = "{日付}";

    public RecurringWork {
        summary = summary.strip();
        if (summary.isEmpty() || summary.length() > FieldValue.SHORT_TEXT_LIMIT) {
            throw new InvalidInputException("a summary is 1 to " + FieldValue.SHORT_TEXT_LIMIT + " characters");
        }
        if (details.length() > FieldValue.LONG_TEXT_LIMIT) {
            throw new InvalidInputException("details fit in " + FieldValue.LONG_TEXT_LIMIT + " characters");
        }
    }

    public String summaryFor(LocalDate scheduledFor) {
        String filled = summary.replace(
                        MONTH_PLACEHOLDER, scheduledFor.getYear() + "年" + scheduledFor.getMonthValue() + "月")
                .replace(
                        DATE_PLACEHOLDER,
                        scheduledFor.getYear() + "年" + scheduledFor.getMonthValue() + "月" + scheduledFor.getDayOfMonth()
                                + "日");
        return filled.length() > FieldValue.SHORT_TEXT_LIMIT
                ? filled.substring(0, FieldValue.SHORT_TEXT_LIMIT)
                : filled;
    }
}
