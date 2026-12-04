package com.example.backend.analytics.report.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public sealed interface ReportRange {

    record Recent(int days) implements ReportRange {}

    record Between(ReportPeriod period) implements ReportRange {}

    static ReportRange of(@Nullable Integer days, @Nullable LocalDate from, @Nullable LocalDate to) {
        if (days != null) {
            return new Recent(days);
        }
        if (from == null || to == null) {
            throw new InvalidInputException("a report needs days, or from and to");
        }
        return new Between(new ReportPeriod(from, to));
    }
}
