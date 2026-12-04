package com.example.backend.analytics.worklog.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.time.LocalDate;

public record WorkLogDraft(int minutes, LocalDate workedOn, String note) {

    public static final int MAX_MINUTES = 24 * 60;
    public static final int NOTE_LIMIT = 1_000;

    public WorkLogDraft {
        if (minutes < 1 || minutes > MAX_MINUTES) {
            throw new InvalidInputException("a work log is between 1 and " + MAX_MINUTES + " minutes");
        }
        note = Text.optional(note, "work log note", NOTE_LIMIT);
    }
}
